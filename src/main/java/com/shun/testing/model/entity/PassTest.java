package com.shun.testing.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 通过审核的测试
 * @TableName pass_test
 */
@TableName(value ="pass_test")
@Data
public class PassTest {
    /**
     * 测试Id
     */
    private Long testId;

    /**
     * 测试名
     */
    private String testName;

    /**
     * 测试描述
     */
    private String testDesc;

    /**
     * 测试链接
     */
    private String testUrl;

    /**
     * 测试类型（得分类，测评类）
     */
    private String testType;

    /**
     * 评分策略（自定义，AI）
     */
    private String scoringStrategy;
}