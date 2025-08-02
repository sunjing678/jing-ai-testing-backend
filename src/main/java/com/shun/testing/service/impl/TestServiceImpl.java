package com.shun.testing.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.constant.CommonConstant;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.mapper.TestMapper;
import com.shun.testing.model.dto.test.TestQueryRequest;
import com.shun.testing.model.entity.Test;

import com.shun.testing.model.entity.User;
import com.shun.testing.model.enums.ReviewStatusEnum;
import com.shun.testing.model.enums.TestScoringStrategyEnum;
import com.shun.testing.model.enums.TestTypeEnum;
import com.shun.testing.model.vo.TestVO;
import com.shun.testing.model.vo.UserVO;
import com.shun.testing.service.TestService;
import com.shun.testing.service.UserService;
import com.shun.testing.utils.SqlUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

 import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 测试服务实现
 *
 * @author shunjing
 * @from shunjing
 */
@Service
@Slf4j
public class TestServiceImpl extends ServiceImpl<TestMapper, Test> implements TestService {

    @Resource
    private UserService userService;

    /**
     * 校验数据
     *
     * @param test
     * @param add      对创建的数据进行校验
     */
    @Override
    public void validTest(Test test, boolean add) {
        ThrowUtils.throwIf(test == null, ErrorCode.PARAMS_ERROR);
        //  从对象中取值
        String testName = test.getTestName();
        String testDesc = test.getTestDesc();
        Integer testType = test.getTestType();
        Integer scoringStrategy = test.getScoringStrategy();
        Integer reviewStatus = test.getReviewStatus();
        // 创建数据时，参数不能为空
        if (add) {
            //  补充校验规则
            ThrowUtils.throwIf(StringUtils.isBlank(testName), ErrorCode.PARAMS_ERROR,"测试名称不能为空");
            ThrowUtils.throwIf(StringUtils.isBlank(testDesc), ErrorCode.PARAMS_ERROR,"测试描述不能为空");
            TestTypeEnum enumByValue = TestTypeEnum.getEnumByValue(testType);
            ThrowUtils.throwIf(enumByValue == null, ErrorCode.PARAMS_ERROR, "测试类型错误");
            TestScoringStrategyEnum enumByValue1 = TestScoringStrategyEnum.getEnumByValue(scoringStrategy);
            ThrowUtils.throwIf(enumByValue1 == null, ErrorCode.PARAMS_ERROR, "评分策略错误");
        }
        // 修改数据时，有参数则校验
        //  补充校验规则
        if (StringUtils.isNotBlank(testName)) {
            ThrowUtils.throwIf(testName.length() > 80, ErrorCode.PARAMS_ERROR, "测试名称不能超过80个字符");
        }
        if (reviewStatus != null){
            ReviewStatusEnum reviewStatusEnum = ReviewStatusEnum.getEnumByValue(reviewStatus);
            ThrowUtils.throwIf(reviewStatusEnum == null, ErrorCode.PARAMS_ERROR,"审核状态错误");
        }
    }

    @Override
    public boolean isTest(Test test) {
        if (test == null) {
            return false;
        }
        Integer testType = test.getTestType();
        TestTypeEnum enumByValue = TestTypeEnum.getEnumByValue(testType);
        ThrowUtils.throwIf(enumByValue == null, ErrorCode.PARAMS_ERROR, "测试类型错误");
        return enumByValue.equals(TestTypeEnum.TEST);
    }

    /**
     * 获取查询条件
     *
     * @param testQueryRequest
     * @return
     */
    @Override
    public QueryWrapper<Test> getQueryWrapper(TestQueryRequest testQueryRequest) {
        QueryWrapper<Test> queryWrapper = new QueryWrapper<>();
        if (testQueryRequest == null) {
            return queryWrapper;
        }
        //  从对象中取值
        Long id = testQueryRequest.getId();
        String testName = testQueryRequest.getTestName();
        String testDesc = testQueryRequest.getTestDesc();
        String testIcon = testQueryRequest.getTestIcon();
        Integer testType = testQueryRequest.getTestType();
        Integer scoringStrategy = testQueryRequest.getScoringStrategy();
        Integer reviewStatus = testQueryRequest.getReviewStatus();
        String reviewMessage = testQueryRequest.getReviewMessage();
        Long reviewerId = testQueryRequest.getReviewerId();
        Long notId = testQueryRequest.getNotId();
        String searchText = testQueryRequest.getSearchText();
        Long userId = testQueryRequest.getUserId();
        String sortField = testQueryRequest.getSortField();
        String sortOrder = testQueryRequest.getSortOrder();

        //  补充需要的查询条件
        // 从多字段中搜索
        if (StringUtils.isNotBlank(searchText)) {
            // 需要拼接查询条件
            queryWrapper.and(qw -> qw.like("testName", searchText).or().like("testDesc", searchText));
        }
        // 模糊查询
        queryWrapper.like(StringUtils.isNotBlank(testName), "testName", testName);
        queryWrapper.like(StringUtils.isNotBlank(testDesc), "testDesc", testDesc);
        queryWrapper.like(StringUtils.isNotBlank(reviewMessage), "reviewMessage", reviewMessage);
        // 精确查询
        queryWrapper.ne(ObjectUtils.isNotEmpty(notId), "id", notId);
        queryWrapper.eq(ObjectUtils.isNotEmpty(id), "id", id);
        queryWrapper.ne(StringUtils.isNotBlank(testIcon), "testIcon", testIcon);
        queryWrapper.eq(ObjectUtils.isNotEmpty(userId), "userId", userId);
        queryWrapper.eq(ObjectUtils.isNotEmpty(testType), "testType", testType);
        queryWrapper.eq(ObjectUtils.isNotEmpty(scoringStrategy), "scoringStrategy", scoringStrategy);
        queryWrapper.eq(ObjectUtils.isNotEmpty(reviewStatus), "reviewStatus", reviewStatus);
        queryWrapper.eq(ObjectUtils.isNotEmpty(reviewerId), "reviewerId", reviewerId);
        // 排序规则
        queryWrapper.orderBy(SqlUtils.validSortField(sortField),
                sortOrder.equals(CommonConstant.SORT_ORDER_ASC),
                sortField);
        return queryWrapper;
    }

    /**
     * 获取测试封装
     *
     * @param test
     * @param request
     * @return
     */
    @Override
    public TestVO getTestVO(Test test, HttpServletRequest request) {
        // 对象转封装类
        TestVO testVO = TestVO.objToVo(test);

        //  可以根据需要为封装对象补充值，不需要的内容可以删除
        // region 可选
        // 1. 关联查询用户信息
        Long userId = test.getUserId();
        User user = null;
        if (userId != null && userId > 0) {
            user = userService.getById(userId);
        }
        UserVO userVO = userService.getUserVO(user);
        testVO.setUser(userVO);

        // endregion

        return testVO;
    }

    /**
     * 分页获取测试封装
     *
     * @param testPage
     * @param request
     * @return
     */
    @Override
    public Page<TestVO> getTestVOPage(Page<Test> testPage, HttpServletRequest request) {
        List<Test> testList = testPage.getRecords();
        Page<TestVO> testVOPage = new Page<>(testPage.getCurrent(), testPage.getSize(), testPage.getTotal());
        if (CollUtil.isEmpty(testList)) {
            return testVOPage;
        }
        // 对象列表 => 封装对象列表
        List<TestVO> testVOList = testList.stream().map(test -> {
            return TestVO.objToVo(test);
        }).collect(Collectors.toList());

        //  可以根据需要为封装对象补充值，不需要的内容可以删除
        // region 可选
        // 1. 关联查询用户信息
        Set<Long> userIdSet = testList.stream().map(Test::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 填充信息
        testVOList.forEach(testVO -> {
            Long userId = testVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            testVO.setUser(userService.getUserVO(user));
        });
        // endregion

        testVOPage.setRecords(testVOList);
        return testVOPage;
    }

}
