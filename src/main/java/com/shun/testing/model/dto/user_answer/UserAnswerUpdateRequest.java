package com.shun.testing.model.dto.user_answer;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 更新答案记录请求
 *
 * @author shunjing
 * @from shunjing
 */
@Data
public class UserAnswerUpdateRequest implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 应用 id
     */
    private Long testId;


    /**
     * 用户答案（JSON 数组）
     */
    private List<String> choices;

    private static final long serialVersionUID = 1L;
}