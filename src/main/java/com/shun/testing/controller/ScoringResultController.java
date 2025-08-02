package com.shun.testing.controller;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shun.testing.annotation.AuthCheck;
import com.shun.testing.common.BaseResponse;
import com.shun.testing.common.DeleteRequest;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.common.ResultUtils;
import com.shun.testing.constant.UserConstant;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;

import com.shun.testing.model.dto.scoring_result.ScoringResultAddRequest;
import com.shun.testing.model.dto.scoring_result.ScoringResultEditRequest;
import com.shun.testing.model.dto.scoring_result.ScoringResultQueryRequest;
import com.shun.testing.model.dto.scoring_result.ScoringResultUpdateRequest;
import com.shun.testing.model.entity.ScoringResult;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.enums.ReviewStatusEnum;
import com.shun.testing.model.vo.ScoringResultVO;
import com.shun.testing.service.ScoringResultService;
import com.shun.testing.service.TestService;
import com.shun.testing.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

 import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Arrays;
import java.util.List;

/**
 * 评分结果接口
 *
 * @author shunjing
 * @from shunjing
 */
@RestController
@RequestMapping("/scoringResult")
@Slf4j
public class ScoringResultController {

    @Resource
    private ScoringResultService scoringResultService;

    @Resource
    private UserService userService;

    @Resource
    private TestService testService;
    // region 增删改查

    /**
     * 创建评分结果
     *
     * @param scoringResultAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    public BaseResponse<Long> addScoringResult(@RequestBody ScoringResultAddRequest scoringResultAddRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(scoringResultAddRequest == null, ErrorCode.PARAMS_ERROR);
        //  在此处将实体类和 DTO 进行转换
        ScoringResult scoringResult = new ScoringResult();
        BeanUtils.copyProperties(scoringResultAddRequest, scoringResult);
        List<String> resultProp = scoringResultAddRequest.getResultProp();
        if(resultProp!= null && !resultProp.isEmpty()){
            scoringResult.setResultProp(JSONUtil.toJsonStr(resultProp));
        }
        // 数据校验
        scoringResultService.validScoringResult(scoringResult, true);
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 只有管理员和创建该测试的用户才能创建评分结果
        Test test = testService.getById(scoringResult.getTestId());
        ThrowUtils.throwIf(test == null,ErrorCode.PARAMS_ERROR,"测试不存在！");
        // 仅本人或管理员可添加评分结果
        if (!test.getUserId().equals(loginUser.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 通过审核的测试才能添评分结果
        ThrowUtils.throwIf(!ReviewStatusEnum.APPROVED.equals(ReviewStatusEnum.getEnumByValue(test.getReviewStatus())),
                ErrorCode.PARAMS_ERROR, "通过审核的测试才能创建评分结果");
        // 如果是测试类，传递的resultProp为[], 设置该字段为null
        validIsTest(scoringResult);
        // 不能创建重名的评分结果
        QueryWrapper<ScoringResult> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("testId",test.getId());
        queryWrapper.eq("resultName", scoringResult.getResultName());
        long count = scoringResultService.count(queryWrapper);
        ThrowUtils.throwIf(count > 0, ErrorCode.PARAMS_ERROR, "评分结果已存在");
        // 1个测试不能创建超过50个评分结果
        QueryWrapper<ScoringResult> scoringResultQueryWrapper = new QueryWrapper<>();
        scoringResultQueryWrapper.eq("testId", scoringResult.getTestId());
        long testScoringResultCount = scoringResultService.count(scoringResultQueryWrapper);
        ThrowUtils.throwIf(testScoringResultCount >= 60, ErrorCode.PARAMS_ERROR, "测试不能创建超过60个评分结果");
        //  填充默认值

        scoringResult.setUserId(loginUser.getId());

        // 写入数据库
        boolean result = scoringResultService.save(scoringResult);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 返回新写入的数据 id
        long newScoringResultId = scoringResult.getId();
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
        return ResultUtils.success(newScoringResultId);
    }

    /**
     * 删除评分结果
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteScoringResult(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getLoginUser(request);
        long id = deleteRequest.getId();
        // 判断是否存在
        ScoringResult oldScoringResult = scoringResultService.getById(id);
        ThrowUtils.throwIf(oldScoringResult == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可删除
        if (!oldScoringResult.getUserId().equals(user.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 操作数据库
        boolean result = scoringResultService.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }
    /**
     * 批量删除
     * @param scoringResultIds
     * @param request
     * @return
     */
    @PostMapping("/delete/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> removeScoringResultByIds(@RequestBody String[] scoringResultIds, HttpServletRequest request)
    {
        // string数组转Long数组
        Long[] scoringResultIdList = Arrays.stream(scoringResultIds)
                .map(Long::valueOf)
                .toArray(Long[]::new);
        ThrowUtils.throwIf(scoringResultIds.length == 0, ErrorCode.PARAMS_ERROR, "评分列表id列表为空");
        // 获取登录用户信息
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户未登录");
        }
        return ResultUtils.success(scoringResultService.removeByIds(Arrays.asList(scoringResultIdList)));
    }
    /**
     * 更新评分结果（仅管理员可用）
     *
     * @param scoringResultUpdateRequest
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateScoringResult(@RequestBody ScoringResultUpdateRequest scoringResultUpdateRequest) {
        if (scoringResultUpdateRequest == null || scoringResultUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        ScoringResult scoringResult = new ScoringResult();
        BeanUtils.copyProperties(scoringResultUpdateRequest, scoringResult);
        List<String> resultProp = scoringResultUpdateRequest.getResultProp();
        if(resultProp!= null && !resultProp.isEmpty()){
            scoringResult.setResultProp(JSONUtil.toJsonStr(resultProp));
        }
        // 数据校验
        scoringResultService.validScoringResult(scoringResult, false);
        // 判断是否存在
        long id = scoringResultUpdateRequest.getId();
        ScoringResult oldScoringResult = scoringResultService.getById(id);
        ThrowUtils.throwIf(oldScoringResult == null, ErrorCode.NOT_FOUND_ERROR);
        // 如果是测试类分数值为null或0 ， 评分类结果resultProp为null或空
        validIsTest(scoringResult);
        // 操作数据库
        boolean result = scoringResultService.updateById(scoringResult);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 根据 id 获取评分结果（封装类）
     *
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<ScoringResultVO> getScoringResultVOById(long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        ScoringResult scoringResult = scoringResultService.getById(id);
        ThrowUtils.throwIf(scoringResult == null, ErrorCode.NOT_FOUND_ERROR);
        // 获取封装类
        return ResultUtils.success(scoringResultService.getScoringResultVO(scoringResult, request));
    }

    /**
     * 分页获取评分结果列表（仅管理员可用）
     *
     * @param scoringResultQueryRequest
     * @return
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<ScoringResult>> listScoringResultByPage(@RequestBody ScoringResultQueryRequest scoringResultQueryRequest) {
        long current = scoringResultQueryRequest.getCurrent();
        long size = scoringResultQueryRequest.getPageSize();
        // 查询数据库
        Page<ScoringResult> scoringResultPage = scoringResultService.page(new Page<>(current, size),
                scoringResultService.getQueryWrapper(scoringResultQueryRequest));
        return ResultUtils.success(scoringResultPage);
    }

    /**
     * 分页获取评分结果列表（封装类）
     *
     * @param scoringResultQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<ScoringResultVO>> listScoringResultVOByPage(@RequestBody ScoringResultQueryRequest scoringResultQueryRequest,
                                                               HttpServletRequest request) {
        long current = scoringResultQueryRequest.getCurrent();
        long size = scoringResultQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<ScoringResult> scoringResultPage = scoringResultService.page(new Page<>(current, size),
                scoringResultService.getQueryWrapper(scoringResultQueryRequest));
        // 获取封装类
        return ResultUtils.success(scoringResultService.getScoringResultVOPage(scoringResultPage, request));
    }

    /**
     * 分页获取当前登录用户创建的评分结果列表
     *
     * @param scoringResultQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/my/list/page/vo")
    public BaseResponse<Page<ScoringResultVO>> listMyScoringResultVOByPage(@RequestBody ScoringResultQueryRequest scoringResultQueryRequest,
                                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(scoringResultQueryRequest == null, ErrorCode.PARAMS_ERROR);
        // 补充查询条件，只查询当前登录用户的数据
        User loginUser = userService.getLoginUser(request);
        scoringResultQueryRequest.setUserId(loginUser.getId());
        long current = scoringResultQueryRequest.getCurrent();
        long size = scoringResultQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<ScoringResult> scoringResultPage = scoringResultService.page(new Page<>(current, size),
                scoringResultService.getQueryWrapper(scoringResultQueryRequest));
        // 获取封装类
        return ResultUtils.success(scoringResultService.getScoringResultVOPage(scoringResultPage, request));
    }

    /**
     * 编辑评分结果（给用户使用）
     *
     * @param scoringResultEditRequest
     * @param request
     * @return
     */
    @PostMapping("/edit")
    public BaseResponse<Boolean> editScoringResult(@RequestBody ScoringResultEditRequest scoringResultEditRequest, HttpServletRequest request) {
        if (scoringResultEditRequest == null || scoringResultEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        ScoringResult scoringResult = new ScoringResult();
        BeanUtils.copyProperties(scoringResultEditRequest, scoringResult);
        List<String> resultProp = scoringResultEditRequest.getResultProp();
        scoringResult.setResultProp(JSONUtil.toJsonStr(resultProp));
        // 数据校验
        scoringResultService.validScoringResult(scoringResult, false);
        User loginUser = userService.getLoginUser(request);

        // 判断是否存在
        long id = scoringResultEditRequest.getId();
        ScoringResult oldScoringResult = scoringResultService.getById(id);
        ThrowUtils.throwIf(oldScoringResult == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可编辑
        if (!oldScoringResult.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 获取测试
        Test test = testService.getById(oldScoringResult.getTestId());
        // 通过审核的测试才能添题目
        ThrowUtils.throwIf(!ReviewStatusEnum.APPROVED.equals(ReviewStatusEnum.getEnumByValue(test.getReviewStatus())),
                ErrorCode.PARAMS_ERROR, "通过审核的测试才能编辑评分结果");
        // 如果是测试类分数值为null或0 ， 评分类结果resultProp为null或空
        validIsTest(oldScoringResult);
        // 操作数据库
        boolean result = scoringResultService.updateById(scoringResult);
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

    private void validIsTest(ScoringResult scoringResult) {
        Test test = testService.getById(scoringResult.getTestId());
        ThrowUtils.throwIf(test == null, ErrorCode.PARAMS_ERROR, "测试不存在");
        boolean isTest = testService.isTest(test);
        if (isTest) {
            ThrowUtils.throwIf(!ObjectUtil.isEmpty(scoringResult.getResultScoreRange()),
                    ErrorCode.PARAMS_ERROR, "测试类分数应该为null");
            ThrowUtils.throwIf(scoringResult.getResultProp() == null,
                    ErrorCode.PARAMS_ERROR, "测试类结果列表应该没有填写");
            scoringResult.setResultScoreRange(null);
        }else {
            ThrowUtils.throwIf(scoringResult.getResultProp() != null, ErrorCode.PARAMS_ERROR, "评分类结果列表应该为空");
            ThrowUtils.throwIf(scoringResult.getResultScoreRange() == null, ErrorCode.PARAMS_ERROR, "评分类分数应该没有填写");
            ThrowUtils.throwIf(scoringResult.getResultScoreRange() < 0 || scoringResult.getResultScoreRange() > 10000,
                    ErrorCode.PARAMS_ERROR, "评分类分数范围错误");
            scoringResult.setResultProp(null);
        }
    }

    // endregion
}
