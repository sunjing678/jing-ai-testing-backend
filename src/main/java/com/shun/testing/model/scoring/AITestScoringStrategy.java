package com.shun.testing.model.scoring;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.manager.ai.TestAiApp;
import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.dto.user_answer.QuestionAnswerByTestDTORes;
import com.shun.testing.model.entity.Question;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.entity.UserAnswer;
import com.shun.testing.model.vo.QuestionVO;
import com.shun.testing.service.QuestionService;
import com.shun.testing.utils.SessionUtils;
import jakarta.annotation.Resource;
import org.jetbrains.annotations.Nullable;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.shun.testing.constant.CacheKeyConstant.AI_TEST_ANSWER_PREFIX;
import static com.shun.testing.constant.LockKeyConstant.AI_TEST_ANSWER_LOCK;
import static com.shun.testing.model.dto.user_answer.QuestionAnswerByTestDTO.getAiTestScoringUserMessage;

@Service
@ScoringStrategyConfig(tesType = 1, scoringStrategyType = 1)
public class AITestScoringStrategy  implements ScoringStrategy{
    @Resource
    private QuestionService questionService;
    @Resource
    private TestAiApp testAiApp;
    @Resource
    private RedissonClient redissonClient;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    // 缓存用户答案
    private final Cache<String, String> answerCacheMap = Caffeine.newBuilder().initialCapacity(1024)   // 缓存5分钟移除
   .expireAfterAccess(5L, TimeUnit.MINUTES).build();
    private String buildCacheKey(Long testId, String choicesStr) {
        return AI_TEST_ANSWER_PREFIX+DigestUtil.md5Hex(testId + ":" + choicesStr);
    }
    @Override
    public UserAnswer doScore(List<String> choices, Test test) throws BusinessException {

        Long testId = test.getId();
        // 先查询本地缓存
        String choicesStr = JSONUtil.toJsonStr(choices);
        String key = buildCacheKey(testId, choicesStr);
        String answerJson = answerCacheMap.getIfPresent(key);
        // 命中缓存则直接返回结果
        UserAnswer userAnswerByCache = getUserAnswerFromCache(test, answerJson, testId, choicesStr);
        if (userAnswerByCache != null) return userAnswerByCache;
        // 查询Redis缓存
        ValueOperations<String, String> stringStringValueOperations = stringRedisTemplate.opsForValue();
        String answerJSON = stringStringValueOperations.get(key);
        UserAnswer userAnswerByRedisCache = getUserAnswerFromCache(test, answerJSON, testId, choicesStr);
        // 如果redis命中
        if (userAnswerByRedisCache != null){
            // 缓存到本地
            answerCacheMap.put(key, answerJSON);
            return userAnswerByRedisCache;
        }
        // 加锁
        RLock lock = redissonClient.getLock(AI_TEST_ANSWER_LOCK);
        try {
            // 尝试加锁，等待2秒，锁有效期5秒
            boolean locked = lock.tryLock(2, 5, TimeUnit.SECONDS);
            if (!locked) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR,"系统繁忙，请稍后重试");
            }
            // 0. 双重检查缓存（获取锁后再次检查）
            answerJson = answerCacheMap.getIfPresent(key);
            UserAnswer userAnswerByCache2 = getUserAnswerFromCache(test, answerJson, testId, choicesStr);
            if (userAnswerByCache2 != null) return userAnswerByCache2;
            answerJSON = stringStringValueOperations.get(key);
            UserAnswer userAnswerByRedisCache2 = getUserAnswerFromCache(test, answerJSON, testId, choicesStr);
            if (userAnswerByRedisCache2 != null){
                // 缓存到本地
                answerCacheMap.put(key, answerJSON);
                return userAnswerByRedisCache2;
            }
            // 1. 根据 id 查询到题目
            Question question = questionService.getOne(
                    Wrappers.lambdaQuery(Question.class).eq(Question::getTestId, testId)
            );
            QuestionVO questionVO = QuestionVO.objToVo(question);
            List<QuestionContentDTO> questionContent = questionVO.getQuestionContent();
            // 2. 调用 AI 获取结果
            // 封装 Prompt
            String userMessage = getAiTestScoringUserMessage(test, questionContent, choices);
            // 获取当前登录用户
            User currentUser = SessionUtils.getCurrentUser();
            // AI 生成
            QuestionAnswerByTestDTORes questionAnswerByTestDTORes = testAiApp.AIGeneratesMultipleQuestionAnswerByTestDTORes(userMessage,currentUser.getId());

            // 3. 构造返回值，填充答案对象的属性
            UserAnswer userAnswer = new UserAnswer();
            userAnswer.setTestId(test.getId());
            userAnswer.setTestType( test.getTestType());
            userAnswer.setScoringStrategy( test.getScoringStrategy());
            userAnswer.setChoices( choicesStr );
            userAnswer.setResultName( questionAnswerByTestDTORes.getResultName());
            userAnswer.setResultDesc( questionAnswerByTestDTORes.getResultDesc());

            // 4. 将结果存入缓存
            answerCacheMap.put(key, JSONUtil.toJsonStr(userAnswer));
            // 生成5-10分钟之间的缓存防止缓存雪崩
            long expireTime = RandomUtil.randomLong(5, 10);
            stringStringValueOperations.set(key, JSONUtil.toJsonStr(userAnswer), expireTime, TimeUnit.MINUTES);
            return userAnswer;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"处理中断，请重试");
        } finally {
            // 6. 确保释放锁
            if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private static @Nullable UserAnswer getUserAnswerFromCache(Test test, String answerJson, Long testId, String choicesStr) {
        if (StrUtil.isNotBlank(answerJson)) {
            UserAnswer userAnswer = JSONUtil.toBean(answerJson, UserAnswer.class);
            userAnswer.setTestId(testId);
            userAnswer.setTestType(test.getTestType());
            userAnswer.setScoringStrategy(test.getScoringStrategy());
            userAnswer.setChoices(choicesStr);
            return userAnswer;
        }
        return null;
    }
}
