package com.shun.testing.model.scoring;

import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.UserAnswer;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 评分策略执行器
 * @author shunjing
 */
@Service
public class ScoringStrategyExecutor {
    // 策略列表
    @Resource
    private List<ScoringStrategy> strategyList; // 策略列表
    /**
     * 执行评分策略
     * @param choices 选择的选项
     * @param test 测试信息
     * @return 用户答卷
     * @throws BusinessException 业务异常
     */
    public UserAnswer doScored(List<String> choices, Test test) throws BusinessException {
        Integer testType = test.getTestType();
        Integer scoringStrategy = test.getScoringStrategy();
        if ( testType == null || scoringStrategy == null){
            throw  new BusinessException(ErrorCode.PARAMS_ERROR,"应用类型或评分策略不能为空");
        }
        // 根据应用类型和评分策略查找对应的策略并执行
        for (ScoringStrategy strategy : strategyList){
            // 判断策略是否与应用类型和评分策略匹配
            if (strategy.getClass().isAnnotationPresent(ScoringStrategyConfig.class)){
                ScoringStrategyConfig config = strategy.getClass().getAnnotation(ScoringStrategyConfig.class);
                // 匹配成功则执行策略
                if (config.tesType() == testType && config.scoringStrategyType() == scoringStrategy){
                    return strategy.doScore(choices,test);
                }
            }
        }
        // 没有找到对应的策略
        throw  new BusinessException(ErrorCode.PARAMS_ERROR,"没有找到对应的评分策略");
    }
}
