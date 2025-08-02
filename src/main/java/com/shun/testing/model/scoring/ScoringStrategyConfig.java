package com.shun.testing.model.scoring;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 评分策略配置注解
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ScoringStrategyConfig {
    /**
     * 应用类型
     * @return
     */
    int tesType();
    /**
     * 评分策略类型
     * @return
     */
    int scoringStrategyType();
}