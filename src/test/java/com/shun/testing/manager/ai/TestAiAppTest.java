package com.shun.testing.manager.ai;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.nacos.common.utils.UuidUtils;
import com.baomidou.mybatisplus.extension.ddl.history.IDdlGenerator;
import com.shun.testing.controller.AiController;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.dto.user_answer.QuestionAnswerByScoreDTORes;
import com.shun.testing.model.dto.user_answer.QuestionAnswerByTestDTORes;
import com.shun.testing.model.entity.DbChatMemory;
import com.shun.testing.model.entity.User;
import com.shun.testing.service.DbChatMemoryService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static com.shun.testing.constant.UserConstant.USER_LOGIN_STATE;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class TestAiAppTest {
    private static final Logger log = LoggerFactory.getLogger(TestAiAppTest.class);
    @Resource
    private TestAiApp testAiApp;
    @Resource
    private AiController aiController;
    @Resource
    private DbChatMemoryService dbChatMemoryService;
    @Test
    void AIGeneratesMultipleQuestions() {
       long chatId = IdUtil.getSnowflakeNextId();
        // 测评类
        String userInput = "MBTI 性格测试，\n" +
                "【【【快来测测你的 MBTI 性格】】】，\n" +
                "测评类，\n" +
                "10，\n" +
                "3";
        // 调用AI
        List<QuestionContentDTO> questionContentDTOS = testAiApp.AIGeneratesMultipleQuestions(userInput,chatId,1L);
        // 断言
        assertNotNull(questionContentDTOS);
        // 得分类
        String userInput2 = "小学数学测验，\n" +
                "【【【小学三年级的数学题】】】，\n" +
                "得分类，\n" +
                "10，\n" +
                "3";
        // 调用AI
        List<QuestionContentDTO> questionContentDTOS2 = testAiApp.AIGeneratesMultipleQuestions(userInput2,chatId,1L);
        // 断言
        assertNotNull(questionContentDTOS2);
    }

    @Test
    void AIGeneratesMultipleQuestionAnswerByTestDTORes() {
        String userInput = "MBTI 性格测试\n" +
                "【【【快来测测你的 MBTI】】】\n" +
                "title:1. 你通常更喜欢,answer:独自工作\n" +
                "title:2. 当安排活动时,answer:喜欢有明确的计划\n" +
                "title:3. 你如何看待规则,answer:认为应该严格遵守\n" +
                "title:4. 在社交场合中,answer:经常是说话的人\n" +
                "title:5. 面对新的挑战,answer:先研究再行动\n" +
                "title:6. 在日常生活中,answer:注重细节和事实\n" +
                "title:7. 做决定时,answer:更多基于逻辑分析\n" +
                "title:8. 对于日常安排,answer:喜欢有结构和常规\n" +
                "title:9. 当遇到问题时,answer:首先考虑可能性\n" +
                "title:10. 你如何看待时间,answer:时间是一种宝贵的资源\n" +
                "title:11.你喜欢一个人做事？,answer:是";

        // 调用AI
        QuestionAnswerByTestDTORes questionAnswerByTestDTORes = testAiApp.AIGeneratesMultipleQuestionAnswerByTestDTORes(userInput,1L);
        // 断言
        assertNotNull(questionAnswerByTestDTORes);

    }

    @Test
    void AIGeneratesMultipleQuestionAnswerByScoreDTORes() {
        String userInput = "应用名称：数学测验\n" +
                "题目列表：\n" +
                "title. 5+3等于多少？: answer=7, score=0\n" +
                "title. 9-4等于多少？: answer=5, score=1\n" +
                "title. 7+2的结果？: answer=9, score=1\n" +
                "title. 6-3等于几？: answer=3, score=1\n" +
                "title. 4+5的和是？: answer=9, score=1\n" +
                "title. 8-2等于多少？: answer=6, score=1\n" +
                "title. 3+6的和？: answer=9, score=1\n" +
                "title. 10-5等于几？: answer=5, score=1\n" +
                "title. 2+7的结果？: answer=9, score=1\n" +
                "title. 7-3等于多少？: answer=4, score=1";
        // 调用AI
        QuestionAnswerByScoreDTORes questionAnswerByScoreDTORes = testAiApp.AIGeneratesMultipleQuestionAnswerByScoreDTORes(userInput,1L);
        // 断言
        assertNotNull(questionAnswerByScoreDTORes);
    }

    @Test
    void ordinaryConversation() {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder
                .getRequestAttributes())
                .getRequest();

        // 模拟用户登录
        User user = new User();
        user.setId(1L);
        request.getSession().setAttribute(USER_LOGIN_STATE,user);
        User loginUser = (User)request.getSession().getAttribute(USER_LOGIN_STATE);
        // 断言
        assertNotNull(loginUser);
        // 创建聊天id
        Long chatId = IdUtil.getSnowflakeNextId();
        // 第一次
        String userInput = "你好,我叫顺境";
        // 查询是否是新对话
        try {
            aiController.getOldDbChatMemory(chatId, loginUser);
        }catch (BusinessException e){
            // 新对话，创建新的对话
            DbChatMemory dbChatMemory = new DbChatMemory();
            dbChatMemory.setUserId(loginUser.getId().toString());
            dbChatMemory.setConversationId(chatId.toString());
            dbChatMemory.setChatTitle(userInput);
            dbChatMemoryService.save(dbChatMemory);
        }

        // 调用AI
        String result = testAiApp.doChat(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第二次
        userInput = "今天广州天河区天气怎么样？";
        result = testAiApp.doChat(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第三次
        userInput = "我想听一首歌曲";
        result = testAiApp.doChat(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第四次
        userInput = "我叫什么,刚刚跟你说过？";
        result = testAiApp.doChat(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
    }

    @Test
    void doChatWithRag() {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder
                .getRequestAttributes())
                .getRequest();

        // 模拟用户登录
        User user = new User();
        user.setId(1L);
        request.getSession().setAttribute(USER_LOGIN_STATE,user);
        User loginUser = (User)request.getSession().getAttribute(USER_LOGIN_STATE);
        // 断言
        assertNotNull(loginUser);
        // 第一次
        String userInput = "你好,我是顺境";
        Long chatId = IdUtil.getSnowflakeNextId();
        // 调用AI
        String result = testAiApp.doChatWithRag(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第二次
        userInput = "我数学不好";
        result = testAiApp.doChatWithRag(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第三次
        userInput = "什么是MBTI？";
        result = testAiApp.doChatWithRag(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
        // 第四次
        userInput = "我是谁？";
        result = testAiApp.doChatWithRag(userInput,chatId,1L);
//        log.info("AI Response:{}", result);
        // 断言
        assertNotNull(result);
    }
}