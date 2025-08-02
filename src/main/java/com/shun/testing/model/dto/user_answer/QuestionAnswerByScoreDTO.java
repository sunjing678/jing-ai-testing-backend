package com.shun.testing.model.dto.user_answer;

import cn.hutool.json.JSONUtil;
import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.entity.Test;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionAnswerByScoreDTO {
    /**
     * 题目
     */
    private String title;

    /**
     * 用户答案
     */
    private String answer;
    /**
     * 得分
     */
    private Integer score;

    public static String getAiScoreScoringUserMessage(Test test, List<QuestionContentDTO> questionContentDTOList, List<String> choices) {
        StringBuilder userMessage = new StringBuilder();
        userMessage.append(String.format("%s，\n",test.getTestName()));
        userMessage.append(String.format("【【【%s】】】，\n",test.getTestDesc()));

        // 根据题目和选项，生成用户答案
        for (int i = 0; i < questionContentDTOList.size(); i++) {
            userMessage.append(String.format("title. %s:",questionContentDTOList.get(i).getTitle()));
            int totalScore = 0;
            List<QuestionContentDTO.Option> options = questionContentDTOList.get(i).getOptions();
            for (QuestionContentDTO.Option option : options) {
                if (choices.get(i).equals(option.getKey())){
                    totalScore += option.getScore();
                    userMessage.append(String.format("answer=%s,",option.getValue()));
                }
            }
            userMessage.append(String.format("score=%s\n",totalScore));
        }
        return userMessage.toString();
    }
}
