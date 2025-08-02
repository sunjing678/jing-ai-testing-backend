package com.shun.testing.controller;

import cn.hutool.json.JSONUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shun.testing.common.BaseResponse;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.common.ResultUtils;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.mapper.UserAnswerMapper;
import com.shun.testing.model.analyse.TestAnswerCountDTO;
import com.shun.testing.model.analyse.TestAnswerResultCountDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.shun.testing.constant.CacheKeyConstant.ANSWER_RESULT_COUNT_PREFIX_KEY;
import static com.shun.testing.constant.CacheKeyConstant.USER_ANSWER_COUNT_KEY;

@RestController
@RequestMapping("/test/statistic")
@Slf4j
public class TestStatisticController {
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    // 缓存用户答案
    private final Cache<String, String> testAnswerCountCacheMap = Caffeine.newBuilder().initialCapacity(1024)   // 缓存30分钟移除
            .expireAfterAccess(30L, TimeUnit.MINUTES).build();

    @Resource
    private UserAnswerMapper userAnswerMapper;

    @GetMapping("/answer_count")
    public BaseResponse<List<TestAnswerCountDTO>> getTestAnswerCount() {
        // 1.查询本地缓存
        String localCacheStr = testAnswerCountCacheMap.getIfPresent(USER_ANSWER_COUNT_KEY);
        if (StringUtils.isNotBlank(localCacheStr)) {
            return ResultUtils.success(JSONUtil.toList(localCacheStr, TestAnswerCountDTO.class));
        }
        // 2.查询redis缓存
        String redisCacheStr = stringRedisTemplate.opsForValue().get(USER_ANSWER_COUNT_KEY);
        if (StringUtils.isNotBlank(redisCacheStr)) {
            List<TestAnswerCountDTO> testAnswerCountDTOS = JSONUtil.toList(redisCacheStr, TestAnswerCountDTO.class);
            // 重置本地缓存
            testAnswerCountCacheMap.put(USER_ANSWER_COUNT_KEY, JSONUtil.toJsonStr(testAnswerCountDTOS));
            return ResultUtils.success(testAnswerCountDTOS);
        }
        List<TestAnswerCountDTO> testAnswerCountDTOS = userAnswerMapper.doTestAnswerCount();
        // 建立缓存
        testAnswerCountCacheMap.put(USER_ANSWER_COUNT_KEY, JSONUtil.toJsonStr(testAnswerCountDTOS));
        // 随机 30 - 60 分钟缓存
        long expire = 30 + (long) (Math.random() * 30);
        stringRedisTemplate.opsForValue().set(USER_ANSWER_COUNT_KEY, JSONUtil.toJsonStr(testAnswerCountDTOS), expire, TimeUnit.MINUTES);
        return ResultUtils.success(testAnswerCountDTOS);
    }
    @GetMapping("/answer_result_count")
    public BaseResponse<List<TestAnswerResultCountDTO>> getTestAnswerResultCount(Long testId) {
        ThrowUtils.throwIf(testId == null || testId <= 0, ErrorCode.PARAMS_ERROR);
        List<TestAnswerResultCountDTO> testAnswerResultCountDTOS = userAnswerMapper.doTestAnswerResultCount(testId);

        return ResultUtils.success(testAnswerResultCountDTOS);
    }
}