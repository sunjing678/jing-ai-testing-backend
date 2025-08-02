package com.shun.testing.model.scoring;

import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.UserAnswer;
import com.shun.testing.model.enums.TestScoringStrategyEnum;
import com.shun.testing.model.enums.TestTypeEnum;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 评分策略上下文
 */
@Service
@Deprecated
public class ScoringStrategyContext {
    @Resource
    private CustomScoreScoringStrategy customScoreScoringStrategy;
    @Resource
    private CustomTestScoringStrategy customTestScoringStrategy;

    public UserAnswer doScored(List<String> choiceList, Test test) throws Exception {
        TestTypeEnum testTypeEnum = TestTypeEnum.getEnumByValue(test.getTestType());
        TestScoringStrategyEnum testScoringStrategyEnum = TestScoringStrategyEnum.getEnumByValue(test.getScoringStrategy());
        if (testTypeEnum == null || testScoringStrategyEnum == null){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"应用类型或评分策略不存在");
        }
        // 根据应用类型和评分策略选择不同的评分策略
        switch (testTypeEnum){ // 应用类型
            case SCORE:
                switch (testScoringStrategyEnum){ // 评分策略
                    case CUSTOM:
                        return customScoreScoringStrategy.doScore(choiceList,test);
                    case AI:
                        break;
                }
                break;
            case TEST:
                switch (testScoringStrategyEnum){ // 评分策略
                    case CUSTOM:
                        return customTestScoringStrategy.doScore(choiceList,test);
                    case AI:
                        break;
                }
                break;
        }
        throw new BusinessException(ErrorCode.SYSTEM_ERROR,"未知的应用类型或评分策略");
    }
}
