package com.shun.testing.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.shun.testing.model.dto.test.TestQueryRequest;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.vo.TestVO;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 测试服务
 *
 * @author shunjing
 * @from shunjing
 */
public interface TestService extends IService<Test> {

    /**
     * 校验数据
     *
     * @param test
     * @param add 对创建的数据进行校验
     */
    void validTest(Test test, boolean add);

    /**
     * 判断是否是测试题
     * @param test
     * @return
     */
    boolean isTest(Test test);
    /**
     * 获取查询条件
     *
     * @param testQueryRequest
     * @return
     */
    QueryWrapper<Test> getQueryWrapper(TestQueryRequest testQueryRequest);
    
    /**
     * 获取测试封装
     *
     * @param test
     * @param request
     * @return
     */
    TestVO getTestVO(Test test, HttpServletRequest request);

    /**
     * 分页获取测试封装
     *
     * @param testPage
     * @param request
     * @return
     */
    Page<TestVO> getTestVOPage(Page<Test> testPage, HttpServletRequest request);
}
