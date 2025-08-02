package com.shun.testing.model.dto.question;

import lombok.Data;

import java.util.List;

@Data
public class QuestionContentDTO {
    private List<Option> options;
    private String title;
    @Data
    public static class Option {
        private String result;
        private String value;
        private String key;
        private int score;
    }
}