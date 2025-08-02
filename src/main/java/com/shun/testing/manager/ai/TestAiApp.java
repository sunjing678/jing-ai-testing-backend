package com.shun.testing.manager.ai;

import com.shun.testing.advisor.MyLoggerAdvisor;
import com.shun.testing.model.dto.question.QuestionContentDTO;
import com.shun.testing.model.dto.user_answer.QuestionAnswerByScoreDTORes;
import com.shun.testing.model.dto.user_answer.QuestionAnswerByTestDTORes;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;

import static com.shun.testing.advisor.MyLoggerAdvisor.USER_ID_KEY;
import static com.shun.testing.constant.AiChatConstant.*;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY;

/**
 * 测试应用Ai
 */
@Component
@Slf4j
public class TestAiApp {
    @Resource
    private MyLoggerAdvisor myLoggerAdvisor;
    @Resource
    private ChatMemory mySQLChatMemory;

    /**
     * 使用云知识库
     */
    @Resource
    private Advisor testAppRagCloudAdvisor;

    private final ChatClient chatClient;

    // 通过构造方法注入模型
    public TestAiApp(ChatModel dashscopeChatModel) {
        chatClient = ChatClient.builder(dashscopeChatModel)
                .build();
    }

    /**
     * 返回题目列表对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public List<QuestionContentDTO> AIGeneratesMultipleQuestions(String message, Long chatId, Long userId) {
        List<QuestionContentDTO> questionContentDTOList = chatClient
                .prompt()
                .system(OPTIMIZED_SYSTEM_PROMPT)
                .user(message)
                // todo 实时生成题目持久化对话信息 - 但是不是必要
//                .advisors(
//                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
//                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .call()
                .entity(new ParameterizedTypeReference<List<QuestionContentDTO>>() {
                });
        log.info("questionContentDTOList: {}", questionContentDTOList);
        return questionContentDTOList;
    }

    /**
     * 流式返回题目列表对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public Flux<String> AIGeneratesMultipleQuestionsWithStream(String message, Long chatId, Long userId) {
        return chatClient
                .prompt()
                .system(OPTIMIZED_SYSTEM_PROMPT)
                .user(message)
                // todo 实时生成题目保存对话信息 - 但是不是必要
//                .advisors(
//                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
//                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .stream()
                .content();
    }

    /**
     * 返回测评类评分结果对话
     * @param message
     * @param userId
     * @return
     */
    public QuestionAnswerByTestDTORes AIGeneratesMultipleQuestionAnswerByTestDTORes(String message, Long userId) {
        QuestionAnswerByTestDTORes questionAnswerByTestDTORes = chatClient
                .prompt()
                .system(ASSESSMENT_JUDGE_PROMPT)
                //  PromptTemplate 对模板字符串的解析上。根本原因是 用户输入数据中的特殊符号（引号和大括号）与模板引擎的占位符语法冲突
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .call()
                .entity(QuestionAnswerByTestDTORes.class);
        log.info("questionAnswerByTestDTORes: {}", questionAnswerByTestDTORes);
        return questionAnswerByTestDTORes;
    }

    /**
     * 返回得分类评分结果列表对话
     * @param message
     * @param userId
     * @return
     */
    public QuestionAnswerByScoreDTORes AIGeneratesMultipleQuestionAnswerByScoreDTORes(String message, Long userId) {
        QuestionAnswerByScoreDTORes questionAnswerByScoreDTORes = chatClient
                .prompt()
                .system(AI_TEST_SCORING_SYSTEM_MESSAGE)
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .call()
                .entity(QuestionAnswerByScoreDTORes.class);
        log.info("questionAnswerByScoreDTORes: {}", questionAnswerByScoreDTORes);
        return questionAnswerByScoreDTORes;
    }


    /**
     * 普通带记忆的对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public String doChat(String message, Long chatId, Long userId) {
        return chatClient
                .prompt()
                .system(AI_CHAT_SYSTEM_MESSAGE)
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                .advisors(
                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 20)) // 最大会话记录为20，超过该记录AI记忆失效
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .call()
                .content();
    }

    /**
     * 普通带记忆的流式对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public Flux<String> doChatByStream(String message, Long chatId, Long userId) {
        return chatClient
                .prompt()
                .system(AI_CHAT_SYSTEM_MESSAGE)
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                .advisors(
                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 20)) // 最大会话记录为20，超过该记录AI记忆失效
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .stream()
                .content();

    }


    /**
     * 带知识库的对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public String doChatWithRag(String message, Long chatId, Long userId) {
        return chatClient
                .prompt()
                .system(AI_CHAT_SYSTEM_MESSAGE_WITH_KNOWLEDGE)
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                .advisors(
                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 20))

                // 应用增强检索服务（云知识库服务）
                .advisors(testAppRagCloudAdvisor)
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .call()
                .content();

    }

    /**
     * 带知识库的流式对话
     * @param message
     * @param chatId
     * @param userId
     * @return
     */
    public Flux<String> doChatWithRagByStream(String message, Long chatId, Long userId) {
        return chatClient
                .prompt()
                .system(AI_CHAT_SYSTEM_MESSAGE_WITH_KNOWLEDGE)
                .user(message)
                .advisors(
                        advisorSpec -> advisorSpec.param(USER_ID_KEY, userId)
                )
                .advisors(
                        new MessageChatMemoryAdvisor(mySQLChatMemory) // 使用注入的chatMemory
                )
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 20))
                // 应用增强检索服务（云知识库服务）
                .advisors(testAppRagCloudAdvisor)
                // 开启日志，便于观察效果
                .advisors(myLoggerAdvisor)
                .stream()
                .content();
    }
}
