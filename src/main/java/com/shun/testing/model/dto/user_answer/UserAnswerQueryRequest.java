package com.shun.testing.model.dto.user_answer;

import com.shun.testing.common.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

/**
 * 查询答案记录请求
 *
 * @author shunjing
 * @from shunjing
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class UserAnswerQueryRequest extends PageRequest implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * id
     */
    private Long notId;

    /**
     * 测试 id
     */
    private Long testId;

    /**
     * 测试类型（0-得分类，1-角色测评类）
     */
    private Integer testType;

    /**
     * 评分策略（0-自定义，1-AI）
     */
    private Integer scoringStrategy;

    /**
     * 用户答案（JSON 数组）
     */
    private String choices;

    /**
     * 评分结果 id
     */
    private Long resultId;

    /**
     * 结果名称，如物流师
     */
    private String resultName;

    /**
     * 结果描述
     */
    private String resultDesc;

    /**
     * 结果图标
     */
    private String resultPicture;

    /**
     * 得分
     */
    private Integer resultScore;

    /**
     * 创建用户 id
     */
    private Long userId;
    /**
     * 搜索词
     */
    private String searchText;
    private static final long serialVersionUID = 1L;
}