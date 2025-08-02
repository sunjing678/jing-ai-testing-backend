package com.shun.testing.utils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.shun.testing.model.entity.PassTest;
import com.shun.testing.model.enums.TestScoringStrategyEnum;
import com.shun.testing.model.enums.TestTypeEnum;
import com.shun.testing.service.PassTestService;
import com.shun.testing.service.TestService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class inputPassTest {
    @Resource
    private TestService testService;
    @Resource
    private PassTestService passTestService;

    private static final String testUrlPrefix = "http://localhost:5173/test/detail/";

    @Test
    public void intPutPassTest(){
        QueryWrapper<com.shun.testing.model.entity.Test> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("reviewStatus",1);
        List<com.shun.testing.model.entity.Test> testList = testService.list(queryWrapper);
        for (com.shun.testing.model.entity.Test test : testList) {
            PassTest passTest = new PassTest();
            passTest.setTestId(test.getId());
            passTest.setTestName(test.getTestName());
            passTest.setTestDesc(test.getTestDesc());
            passTest.setTestUrl(testUrlPrefix + test.getId());
            TestTypeEnum enumByValue = TestTypeEnum.getEnumByValue(test.getTestType());
            TestScoringStrategyEnum enumByValue1 = TestScoringStrategyEnum.getEnumByValue(test.getScoringStrategy());
            if (enumByValue != null) {
                passTest.setTestType(enumByValue.getText());
            }
            if (enumByValue1 != null) {
                passTest.setScoringStrategy(enumByValue1.getText());
            }
            passTestService.save(passTest);
        }
    }
}
