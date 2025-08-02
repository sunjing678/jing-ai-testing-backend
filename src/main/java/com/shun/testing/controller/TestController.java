package com.shun.testing.controller;

import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shun.testing.annotation.AuthCheck;
import com.shun.testing.common.*;
import com.shun.testing.constant.UserConstant;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.model.dto.test.TestAddRequest;
import com.shun.testing.model.dto.test.TestEditRequest;
import com.shun.testing.model.dto.test.TestQueryRequest;
import com.shun.testing.model.dto.test.TestUpdateRequest;
import com.shun.testing.model.entity.Question;
import com.shun.testing.model.entity.ScoringResult;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.enums.ReviewStatusEnum;
import com.shun.testing.model.vo.TestVO;
import com.shun.testing.service.QuestionService;
import com.shun.testing.service.ScoringResultService;
import com.shun.testing.service.TestService;
import com.shun.testing.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

 import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.shun.testing.constant.CacheKeyConstant.TEST_VO_PAGE_CACHE_KEY;

/**
 * 测试接口
 *
 * @author shunjing
 * @from shunjing
 */
@RestController
@RequestMapping("/test")
@Slf4j
public class TestController {

    @Resource
    private TestService testService;

    @Resource
    private UserService userService;

    @Resource
    private QuestionService questionService;

    @Resource
    private ScoringResultService scoringResultService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    // region 增删改查

    /**
     * 创建测试
     *
     * @param testAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    public BaseResponse<Long> addTest(@RequestBody TestAddRequest testAddRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(testAddRequest == null, ErrorCode.PARAMS_ERROR);
        //  在此处将实体类和 DTO 进行转换
        Test test = new Test();
        BeanUtils.copyProperties(testAddRequest, test);
        // 数据校验
        testService.validTest(test, true);
        //  填充默认值
        User loginUser = userService.getLoginUser(request);
        test.setUserId(loginUser.getId());
        test.setReviewStatus(ReviewStatusEnum.REVIEWING.getValue());
        // 如果是管理员创建，自动过审
        if (userService.isAdmin(request)) {
            test.setReviewStatus(ReviewStatusEnum.APPROVED.getValue());
            test.setReviewerId(loginUser.getId());
            test.setReviewTime(new Date());
            test.setReviewMessage("管理员自动通过");
        }
        // 写入数据库
        boolean result = testService.save(test);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 返回新写入的数据 id
        long newTestId = test.getId();
        return ResultUtils.success(newTestId);
    }

    /**
     * 删除测试
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @Transactional
    public BaseResponse<Boolean> deleteTest(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getLoginUser(request);
        long id = deleteRequest.getId();
        // 判断是否存在
        Test oldTest = testService.getById(id);
        ThrowUtils.throwIf(oldTest == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可删除
        if (!oldTest.getUserId().equals(user.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 获取到题目信息
        QueryWrapper<Question> questionQueryWrapper = new QueryWrapper<>();
        questionQueryWrapper.eq("testId", id);
        Question question = questionService.getOne(questionQueryWrapper);
        // 获取到评分信息
        QueryWrapper<ScoringResult> scoringResultQueryWrapper = new QueryWrapper<>();
        scoringResultQueryWrapper.eq("testId", id);
        List<ScoringResult> scoringResults = scoringResultService.list(scoringResultQueryWrapper);
        Set<Long> scoringResultIds = scoringResults.stream().map(ScoringResult::getTestId).collect(Collectors.toSet());
        // 操作数据库
        boolean result = testService.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        if (question != null){
            // 删除题目
            questionService.removeById(question.getId());
        }
        if (!scoringResultIds.isEmpty()){
            // 删除评分结果
            scoringResultService.removeBatchByIds(scoringResultIds);
        }
        return ResultUtils.success(true);
    }
    /**
     * 批量删除
     * @param testIds
     * @param request
     * @return
     */
    @PostMapping("/delete/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Transactional
    public BaseResponse<Boolean> removeTestByIds(@RequestBody String[] testIds, HttpServletRequest request)
    {
        // string数组转Long数组
        Long[] testIdList = Arrays.stream(testIds)
                .map(Long::valueOf)
                .toArray(Long[]::new);
        ThrowUtils.throwIf(testIds.length == 0, ErrorCode.PARAMS_ERROR, "测试id列表为空");
        // 获取登录用户信息
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户未登录");
        }

        // 获取所有测试题目
        QueryWrapper<Question> questionQueryWrapper = new QueryWrapper<>();
        questionQueryWrapper.in("testId", testIdList);
        List<Question> questions = questionService.list(questionQueryWrapper);
        Set<Long> questionIds = questions.stream().map(Question::getId).collect(Collectors.toSet());
        // 获取所有评分结果
        QueryWrapper<ScoringResult> scoringResultQueryWrapper = new QueryWrapper<>();
        scoringResultQueryWrapper.in("testId", testIdList);
        List<ScoringResult> scoringResults = scoringResultService.list(scoringResultQueryWrapper);
        Set<Long> scoringResultIds = scoringResults.stream().map(ScoringResult::getTestId).collect(Collectors.toSet());
        boolean removed = testService.removeByIds(Arrays.asList(testIdList));
        if (!questions.isEmpty()){
            boolean isDone = questionService.removeByIds(questionIds);
            ThrowUtils.throwIf(!isDone, ErrorCode.OPERATION_ERROR);
        }
        if (!scoringResults.isEmpty()){
            boolean isFinal = scoringResultService.removeBatchByIds(scoringResultIds);
            ThrowUtils.throwIf(!isFinal, ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(removed);
    }
    /**
     * 更新测试（仅管理员可用）
     *
     * @param testUpdateRequest
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateTest(@RequestBody TestUpdateRequest testUpdateRequest) {
        if (testUpdateRequest == null || testUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        Test test = new Test();
        BeanUtils.copyProperties(testUpdateRequest, test);
        // 数据校验
        testService.validTest(test, false);
        // 判断是否存在
        long id = testUpdateRequest.getId();
        Test oldTest = testService.getById(id);
        ThrowUtils.throwIf(oldTest == null, ErrorCode.NOT_FOUND_ERROR);
        // 操作数据库
        boolean result = testService.updateById(test);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 根据 id 获取测试（封装类）
     *
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<TestVO> getTestVOById(long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Test test = testService.getById(id);
        ThrowUtils.throwIf(test == null, ErrorCode.NOT_FOUND_ERROR);
        // 获取封装类
        return ResultUtils.success(testService.getTestVO(test, request));
    }

    /**
     * 分页获取测试列表（仅管理员可用）
     *
     * @param testQueryRequest
     * @return
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<Test>> listTestByPage(@RequestBody TestQueryRequest testQueryRequest) {
        long current = testQueryRequest.getCurrent();
        long size = testQueryRequest.getPageSize();
        // 查询数据库
        Page<Test> testPage = testService.page(new Page<>(current, size),
                testService.getQueryWrapper(testQueryRequest));
        return ResultUtils.success(testPage);
    }

    /**
     * 分页获取测试列表（封装类）
     *
     * @param testQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<TestVO>> listTestVOByPage(@RequestBody TestQueryRequest testQueryRequest,
                                                       HttpServletRequest request) {
        long current = testQueryRequest.getCurrent();
        long size = testQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<Test> testPage = testService.page(new Page<>(current, size),
                testService.getQueryWrapper(testQueryRequest));
        // 获取封装类
        return ResultUtils.success(testService.getTestVOPage(testPage, request));
    }
    // 本地缓存
    private final Cache<String, String> testVOByPageCacheMap = Caffeine.newBuilder().initialCapacity(1024)   // 缓存1分钟移除
            .expireAfterAccess(1L, TimeUnit.MINUTES).build();
    // 生成唯一缓存键方法
    private String generateCacheKey(TestQueryRequest request) {
        Map<String, Object> keyMap = new LinkedHashMap<>();
        keyMap.put("current", request.getCurrent());
        keyMap.put("pageSize", request.getPageSize());
        keyMap.put("name", request.getSearchText());
        return TEST_VO_PAGE_CACHE_KEY+ ":" + SecureUtil.md5(JSONUtil.toJsonStr(keyMap));
    }
    @PostMapping("/list/page/vo/cache")
    public BaseResponse<Page<TestVO>> listTestVOByPageCache(@RequestBody TestQueryRequest testQueryRequest,
                                                       HttpServletRequest request) {
        long current = testQueryRequest.getCurrent();
        long size = testQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        String cacheKey = generateCacheKey(testQueryRequest);
        // 1. 查询本地缓存
        String localCacheStr = testVOByPageCacheMap.getIfPresent(cacheKey);
        if(StringUtils.isNotBlank(localCacheStr)){
            Page<TestVO> localPageCache = JSONUtil.toBean(localCacheStr, new TypeReference<Page<TestVO>>() {}, false);

            return ResultUtils.success(localPageCache);
        }
        // 2. 查询redis 缓存
        String redisCacheStr = stringRedisTemplate.opsForValue().get(cacheKey);
        if(StringUtils.isNotBlank(redisCacheStr)){
            Page<TestVO> redisPageCache = JSONUtil.toBean(redisCacheStr, new TypeReference<Page<TestVO>>() {}, false);

            testVOByPageCacheMap.put(cacheKey, redisCacheStr);
            return ResultUtils.success(redisPageCache);
        }
        // 查询数据库
        Page<Test> testPage = testService.page(new Page<>(current, size),
                testService.getQueryWrapper(testQueryRequest));
        Page<TestVO> testVOPage = testService.getTestVOPage(testPage, request);
        // 建立缓存
        String testVOPageStr = JSONUtil.toJsonStr(testVOPage);
        testVOByPageCacheMap.put(cacheKey, testVOPageStr);
        // 设置过期时间随120-180秒
        long expireTime =  120 + new Random().nextInt(60);
        stringRedisTemplate.opsForValue().set(cacheKey, testVOPageStr, expireTime, TimeUnit.SECONDS);
        // 获取封装类
        return ResultUtils.success(testVOPage);
    }
    /**
     * 分页获取当前登录用户创建的测试列表
     *
     * @param testQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/my/list/page/vo")
    public BaseResponse<Page<TestVO>> listMyTestVOByPage(@RequestBody TestQueryRequest testQueryRequest,
                                                         HttpServletRequest request) {
        ThrowUtils.throwIf(testQueryRequest == null, ErrorCode.PARAMS_ERROR);
        // 补充查询条件，只查询当前登录用户的数据
        User loginUser = userService.getLoginUser(request);
        testQueryRequest.setUserId(loginUser.getId());
        long current = testQueryRequest.getCurrent();
        long size = testQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<Test> testPage = testService.page(new Page<>(current, size),
                testService.getQueryWrapper(testQueryRequest));
        // 获取封装类
        return ResultUtils.success(testService.getTestVOPage(testPage, request));
    }

    /**
     * 编辑测试（给用户使用）
     *
     * @param testEditRequest
     * @param request
     * @return
     */
    @PostMapping("/edit")
    public BaseResponse<Boolean> editTest(@RequestBody TestEditRequest testEditRequest, HttpServletRequest request) {
        if (testEditRequest == null || testEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        Test test = new Test();
        BeanUtils.copyProperties(testEditRequest, test);
        // 数据校验
        testService.validTest(test, false);
        User loginUser = userService.getLoginUser(request);
        // 判断是否存在
        long id = testEditRequest.getId();
        Test oldTest = testService.getById(id);
        ThrowUtils.throwIf(oldTest == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可编辑
        if (!oldTest.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 操作数据库
        boolean result = testService.updateById(test);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 如果是管理员不修改-审核状态
        if (!userService.isAdmin(loginUser)) {
            // 编辑成功修改用户审核为未审核
            test.setReviewerId(0L);
            test.setReviewStatus(0);
            test.setReviewMessage("");
            test.setReviewTime(null);
            boolean updated = testService.updateById(test);
            ThrowUtils.throwIf(!updated,ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(true);
    }

    // endregion

    /**
     * 审核应用
     *
     * @param reviewRequest
     * @param request
     * @return
     */
    @PostMapping("/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> reviewTest(@RequestBody ReviewRequest reviewRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(reviewRequest == null, ErrorCode.PARAMS_ERROR);
        Long id = reviewRequest.getId();
        Integer reviewStatus = reviewRequest.getReviewStatus();
        // 校验
        ReviewStatusEnum reviewStatusEnum = ReviewStatusEnum.getEnumByValue(reviewStatus);
        if (id == null || reviewStatusEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 判断是否存在
        Test oldTest = testService.getById(id);
        ThrowUtils.throwIf(oldTest == null, ErrorCode.NOT_FOUND_ERROR);
        // 已是该状态，不用再次审核
        if (oldTest.getReviewStatus().equals(reviewStatus)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请勿重复审核");
        }
        // 更新审核状态
        User loginUser = userService.getLoginUser(request);
        Test test = new Test();
        test.setId(id);
        test.setReviewStatus(reviewStatus);
        test.setReviewMessage(reviewRequest.getReviewMessage());
        test.setReviewerId(loginUser.getId());
        test.setReviewTime(new Date());
        boolean result = testService.updateById(test);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }
}
