package com.shun.testing.model.dto.user_answer;

import lombok.Data;

@Data
public class QuestionAnswerByScoreDTORes {
    /**
     * 结果名称
     */
    private String resultName;

    /**
     * 结果描述
     */
    private String resultDesc;

    /**
     * 得分
     */
    private Integer totalScore;
}
