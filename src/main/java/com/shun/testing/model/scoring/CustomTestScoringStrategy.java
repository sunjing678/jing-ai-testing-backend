package com.shun.testing.model.scoring;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.entity.Question;
import com.shun.testing.model.entity.ScoringResult;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.UserAnswer;
import com.shun.testing.service.QuestionService;
import com.shun.testing.service.ScoringResultService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@ScoringStrategyConfig(tesType = 1, scoringStrategyType = 0)
public class CustomTestScoringStrategy implements ScoringStrategy {
    @Resource
    private QuestionService questionService;
    @Resource
    private ScoringResultService scoringResultService;

    @Override
    public UserAnswer doScore(List<String> choices, Test test) throws BusinessException {
        // 1. 根据 id 查询到题目和题目结果信息
        Question question = questionService.getOne(
                Wrappers.lambdaQuery(Question.class)
                        .eq(Question::getTestId, test.getId()));

        // 1.1 获取所有题目列表
        List<QuestionContentDTO> questionContentDTOList = JSONUtil.toList(question.getQuestionContent(), QuestionContentDTO.class);
        ThrowUtils.throwIf(questionContentDTOList.isEmpty(), ErrorCode.OPERATION_ERROR, "题目内容列表为空");
        // 1.2 获取评分结果列表
        List<ScoringResult> scoringResultList = scoringResultService.list(
                Wrappers.lambdaQuery(ScoringResult.class)
                        .eq(ScoringResult::getTestId, test.getId()));
        ThrowUtils.throwIf(scoringResultList.isEmpty(), ErrorCode.OPERATION_ERROR, "评分结果列表为空");
        // 2. 判断用户答案是否正确
        // 2.1. 创建题目索引到选项映射的查找表 如 [{A:I,B:E},{A:I,B:E},{A:I,B:E},{A:S,B:N},{A:S,B:N},{A:T,B:F},{A:J,B:P}] size=7
        List<Map<String, String>> questionMap = new ArrayList<>();
        for (QuestionContentDTO questionContentDTO: questionContentDTOList) {
            Map<String, String> map = new HashMap<>();
            for (QuestionContentDTO.Option option : questionContentDTO.getOptions()) {
                map.put(option.getKey(), option.getResult());
            }
            questionMap.add(map);
        }
        // 2.1.2. 统计每个特征（如'I','E'）的出现次数 ["A","B","B","A","A","A","B"] -> {I:1,E:2,S:2,T:1,P:1} -> ESTP
        Map<String, Integer> resultCount = new HashMap<>();
        for (int i = 0; i < choices.size(); i++) {
            if (i < questionMap.size()) {
                String answer = choices.get(i);
                Map<String, String> currentMap = questionMap.get(i);
                if (currentMap.containsKey(answer)) {
                    String result = currentMap.get(answer);
                    resultCount.put(result, resultCount.getOrDefault(result, 0) + 1);
                }
            }
        }
        // 3. 计算每个评分结果的得分并找出最高分
        ScoringResult maxScoringResult = scoringResultList.get(0); // 默认为第一个
        int maxScore = -1;

        for (ScoringResult res : scoringResultList) {
            int score = 0;
            List<String> resultProp = JSONUtil.toList(res.getResultProp(), String.class);
            for (String prop : resultProp) {
                score += resultCount.getOrDefault(prop, 0);
            }
            if (score > maxScore) {
                maxScore = score;
                maxScoringResult = res;
            }
        }
        // 4. 构造UserAnswer对象并返回
        UserAnswer userAnswer = new UserAnswer();
        userAnswer.setTestId(test.getId());
        userAnswer.setTestType( test.getTestType());
        userAnswer.setScoringStrategy( test.getScoringStrategy());
        userAnswer.setChoices( JSONUtil.toJsonStr(choices));
        userAnswer.setResultId( maxScoringResult.getId());
        userAnswer.setResultName( maxScoringResult.getResultName());
        userAnswer.setResultDesc( maxScoringResult.getResultDesc());
        userAnswer.setResultPicture( maxScoringResult.getResultPicture());

        return userAnswer;
    }
}
