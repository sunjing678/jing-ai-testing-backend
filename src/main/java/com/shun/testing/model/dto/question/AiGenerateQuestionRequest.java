package com.shun.testing.model.dto.question;

import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.enums.TestTypeEnum;
import lombok.Data;

import java.io.Serializable;

@Data
public class AiGenerateQuestionRequest implements Serializable {

    /**
     * id
     */
    private Long testId;

    /**
     * 题目数
     */
    int questionNumber = 10;

    /**
     * 选项数
     */
    int optionNumber = 2;

    private static final long serialVersionUID = 1L;
    // 格式化 prompt
    public String getGenerateQuestionUserMessage(Test test, int questionNumber, int optionNumber) {
        StringBuilder userMessage = new StringBuilder();
        userMessage.append(String.format("%s，\n",test.getTestName()));
        userMessage.append(String.format("【【【%s】】】，\n",test.getTestDesc()));
        TestTypeEnum enumByValue = TestTypeEnum.getEnumByValue(test.getTestType());
        ThrowUtils.throwIf(enumByValue == null, ErrorCode.PARAMS_ERROR, "测试类型错误");
        userMessage.append(String.format("%s，\n",enumByValue.getText()));
        userMessage.append(String.format("%d，\n",questionNumber));
        userMessage.append(String.format("%d",optionNumber));
        return userMessage.toString();
    }
}