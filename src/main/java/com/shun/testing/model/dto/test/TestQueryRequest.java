package com.shun.testing.model.dto.test;

import com.shun.testing.common.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 查询测试请求
 *
 * @author shunjing
 * @from shunjing
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class TestQueryRequest extends PageRequest implements Serializable {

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

    /**
     * id
     */
    private Long notId;

    /**
     * 搜索词
     */
    private String searchText;


    /**
     * 创建用户 id
     */
    private Long userId;

    private static final long serialVersionUID = 1L;
}