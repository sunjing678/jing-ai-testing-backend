package com.shun.testing.model.dto.test;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 创建测试请求
 *
 * @author shunjing
 * @from shunjing
 */
@Data
public class TestAddRequest implements Serializable {

    /**
     * 测试名
     */
    private String testName;

    /**
     * 测试描述
     */
    private String testDesc;

    /**
     * 测试图标
     */
    private String testIcon;

    /**
     * 测试类型（0-得分类，1-测评类）
     */
    private Integer testType;

    /**
     * 评分策略（0-自定义，1-AI）
     */
    private Integer scoringStrategy;

    private static final long serialVersionUID = 1L;
}