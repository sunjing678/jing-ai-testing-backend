package com.shun.testing.model.dto.user_answer;

import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.entity.Test;
import lombok.Data;

import java.util.List;

@Data
public class QuestionAnswerByTestDTO {

    /**
     * 题目
     */
    private String title;

    /**
     * 用户答案
     */
    private String answer;

    public static String getAiTestScoringUserMessage(Test test, List<QuestionContentDTO> questionContentDTOList, List<String> choices) {
        StringBuilder userMessage = new StringBuilder();
        userMessage.append(String.format("%s，\n",test.getTestName()));
        userMessage.append(String.format("【【【%s】】】，\n",test.getTestDesc()));
        for (int i = 0; i < questionContentDTOList.size(); i++) {
            userMessage.append(String.format("title:%s,",questionContentDTOList.get(i).getTitle()));
            List<QuestionContentDTO.Option> options = questionContentDTOList.get(i).getOptions();
            for (QuestionContentDTO.Option option : options) {
                if (choices.get(i).equals(option.getKey())){
                    userMessage.append(String.format("answer:%s\n",option.getValue()));
                }
            }
        }
        return userMessage.toString();
    }
}
