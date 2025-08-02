package com.shun.testing.model.dto.test;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 更新测试请求
 *
 * @author shunjing
 * @from shunjing
 */
@Data
public class TestUpdateRequest implements Serializable {

    /**
     * id
     */
    private Long id;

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

    /**
     * 审核状态：0-待审核, 1-通过, 2-拒绝
     */
    private Integer reviewStatus;

    /**
     * 审核信息
     */
    private String reviewMessage;

    /**
     * 审核人 id
     */
    private Long reviewerId;

    private static final long serialVersionUID = 1L;
}