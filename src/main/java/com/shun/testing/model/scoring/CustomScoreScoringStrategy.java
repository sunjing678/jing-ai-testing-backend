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

import java.util.*;

@Service
@ScoringStrategyConfig(tesType = 0, scoringStrategyType = 0)
public class CustomScoreScoringStrategy implements ScoringStrategy{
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
        // 2.1. 创建题目索引到选项映射的查找表 如 [{A:10,B:0},{A:10,B:0},{A:10,B:0},{A:0,B:10},{A:10,B:0}] size=5
        List<Map<String, Integer>> questionMap = new ArrayList<>();
        for (QuestionContentDTO questionContentDTO: questionContentDTOList) {
            Map<String, Integer> map = new HashMap<>();
            for (QuestionContentDTO.Option option : questionContentDTO.getOptions()) {
                map.put(option.getKey(), option.getScore());
            }
            questionMap.add(map);
        }
        // 2.1.2. 统计每个选项的得分并相加 ["A","B","B","A","A"] -> 10 + 0 + 0 + 0 + 10 = 20
        int totalScore = 0;
        for (int i = 0; i < choices.size(); i++) {
            if (i < questionMap.size()) {
                String answer = choices.get(i);
                Map<String, Integer> currentMap = questionMap.get(i);
                if (currentMap.containsKey(answer)) {
                    int score = currentMap.get(answer);
                    totalScore += score;
                }
            }
        }
        // 3. 遍历评分结果，找到一个用户分数大于得分范围的结果，作为最终结果  totalScore >= 60 -> 及格 >=90 = 优秀
        // 3.1 scoringResultList按照getResultScoreRange()升序排序
        scoringResultList.sort(Comparator.comparingInt(ScoringResult::getResultScoreRange));
        // scoringResultList.get(0)拿到最低getResultScoreRange() 的ScoringResult
        ScoringResult maxScoringResult = scoringResultList.get(0);
        for (ScoringResult scoringResult : scoringResultList) {
            if (totalScore >= scoringResult.getResultScoreRange()) {
                maxScoringResult = scoringResult;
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
        userAnswer.setResultScore( totalScore);

        return userAnswer;
    }
}
