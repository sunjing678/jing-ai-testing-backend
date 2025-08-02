package com.shun.testing.controller;

import com.shun.testing.model.dto.question.AiGenerateQuestionRequest;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class QuestionControllerTest {
    @Resource
    private QuestionController questionController;
    @Test
    void aiGenerateQuestionSSE() throws InterruptedException {
        AiGenerateQuestionRequest request = new AiGenerateQuestionRequest();
        request.setTestId(3L);
        request.setQuestionNumber(10);
        request.setOptionNumber(2);
//
//        questionController.aiGenerateQuestionSSE(request, false);
//        questionController.aiGenerateQuestionSSE(request, false);
//        questionController.aiGenerateQuestionSSE(request, true);

        Thread.sleep(1000000L);
    }
}