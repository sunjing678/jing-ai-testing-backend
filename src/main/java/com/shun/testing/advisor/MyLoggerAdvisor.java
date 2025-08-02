package com.shun.testing.advisor;

import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.model.entity.User;
import com.shun.testing.service.UserService;
import com.shun.testing.utils.SessionUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.client.advisor.api.*;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.concurrent.TimeUnit;

import static com.shun.testing.constant.LockKeyConstant.AI_COUNT_TOKEN_LOCK;

/**
 * 自定义日志 Advisor
 * 打印 info 级别日志、只输出单次用户提示词和 AI 回复的文本
 */
@Slf4j
@Component
public class MyLoggerAdvisor implements CallAroundAdvisor, StreamAroundAdvisor {

    public static final String USER_ID_KEY = "user_id_key";

    @Resource
    private UserService userService;
    @Resource
    private RedissonClient redissonClient;
    @Override
    public String getName() {
        return this.getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return 999;
    }

    private AdvisedRequest before(AdvisedRequest request) {
        log.info("AI Request: {}", request.userText());
        return request;
    }

    private void observeAfter(AdvisedResponse advisedResponse) {
        log.info("AI Response: {}", advisedResponse.response().getResult().getOutput().getText());
        log.info("AI Usage: {}", advisedResponse.response().getMetadata().getUsage().getTotalTokens());
        // 计算token使用- 加分布式锁
        // 加锁
        RLock lock = redissonClient.getLock(AI_COUNT_TOKEN_LOCK);
        try{
            boolean locked = lock.tryLock(2, 5, TimeUnit.SECONDS);
            if (!locked) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR,"系统繁忙，请稍后重试");
            }
            // 从请求上下文获取UserId
            Long userId = (Long) advisedResponse.adviseContext().get(USER_ID_KEY);
            User user = userService.getById(userId);
            // todo 将更新操作放入MQ中,异步处理,防止阻塞
            long newToken = user.getRemainingToken() - advisedResponse.response().getMetadata().getUsage().getTotalTokens();
            // 防止负数（根据业务需求处理）
            newToken = Math.max(newToken, 0);

            user.setRemainingToken(newToken);
            boolean updated = userService.updateById(user);

            ThrowUtils.throwIf(!updated, ErrorCode.SYSTEM_ERROR);
        }catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"处理中断，请重试");
        } finally {
            //  确保释放锁
            if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public AdvisedResponse aroundCall(AdvisedRequest advisedRequest, CallAroundAdvisorChain chain) {
        advisedRequest = this.before(advisedRequest);
        AdvisedResponse advisedResponse = chain.nextAroundCall(advisedRequest);
        this.observeAfter(advisedResponse);
        return advisedResponse;
    }

    public Flux<AdvisedResponse> aroundStream(AdvisedRequest advisedRequest, StreamAroundAdvisorChain chain) {
        advisedRequest = this.before(advisedRequest);
        Flux<AdvisedResponse> advisedResponses = chain.nextAroundStream(advisedRequest);
        return (new MessageAggregator()).aggregateAdvisedResponse(advisedResponses, this::observeAfter);
    }
}
