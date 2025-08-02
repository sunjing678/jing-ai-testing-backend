package com.shun.testing.model.scoring;

import com.shun.testing.exception.BusinessException;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.UserAnswer;

import java.util.List;

public interface ScoringStrategy {

    /**
     * 执行评分
     *
     * @param choices
     * @param test
     * @return
     * @throws BusinessException
     */
    UserAnswer doScore(List<String> choices, Test test) throws BusinessException;
}