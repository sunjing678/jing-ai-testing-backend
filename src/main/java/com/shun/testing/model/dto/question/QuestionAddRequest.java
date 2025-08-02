package com.shun.testing.model.dto.question;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 创建题目请求
 *
 * @author shunjing
 * @from shunjing
 */
@Data
public class QuestionAddRequest implements Serializable {

    /**
     * 题目内容（json格式）
     */
    private List<QuestionContentDTO> questionContent;

    /**
     * 测试 id
     */
    private Long testId;



    private static final long serialVersionUID = 1L;
}