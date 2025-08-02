package com.shun.testing.controller;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.xiaoymin.knife4j.core.util.StrUtil;
import com.shun.testing.annotation.AuthCheck;
import com.shun.testing.common.BaseResponse;
import com.shun.testing.common.DeleteRequest;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.common.ResultUtils;
import com.shun.testing.constant.UserConstant;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.manager.ai.TestAiApp;
import com.shun.testing.model.dto.question.*;
import com.shun.testing.model.entity.Question;
import com.shun.testing.model.entity.Test;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.enums.ReviewStatusEnum;
import com.shun.testing.model.vo.QuestionVO;
import com.shun.testing.service.QuestionService;
import com.shun.testing.service.TestService;
import com.shun.testing.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 题目接口
 *
 * @author shunjing
 * @from shunjing
 */
@RestController
@RequestMapping("/question")
@Slf4j
public class QuestionController {

    @Resource
    private QuestionService questionService;

    @Resource
    private UserService userService;
    @Resource
    private TestService testService;

    // region 增删改查

    /**
     * 创建题目
     *
     * @param questionAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    public BaseResponse<Long> addQuestion(@RequestBody QuestionAddRequest questionAddRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(questionAddRequest == null, ErrorCode.PARAMS_ERROR);
        //  在此处将实体类和 DTO 进行转换
        Question question = new Question();
        List<QuestionContentDTO> questionContent = questionAddRequest.getQuestionContent();
        question.setQuestionContent(JSONUtil.toJsonStr(questionContent));
        BeanUtils.copyProperties(questionAddRequest, question);
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 数据校验
        questionService.validQuestion(question, true);
        // 测试类型校验
        Test test = testService.getById(question.getTestId());
        ThrowUtils.throwIf(test == null, ErrorCode.PARAMS_ERROR, "测试不存在！");
        boolean isTest = testService.isTest(test);
        // 只有管理员和创建该测试的用户才能创建题目

        // 仅本人或管理员可添加题目
        if (!test.getUserId().equals(loginUser.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 通过审核的测试才能添题目
        ThrowUtils.throwIf(!ReviewStatusEnum.APPROVED.equals(ReviewStatusEnum.getEnumByValue(test.getReviewStatus())),
                ErrorCode.PARAMS_ERROR, "通过审核的测试才能创建题目");
        // 一个测试只能添加一份题目
        QueryWrapper<Question> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("testId", question.getTestId());
        long count = questionService.count(queryWrapper);
        ThrowUtils.throwIf(count > 0, ErrorCode.OPERATION_ERROR, "一个测试只能添加一份题目");
        // 测试题校验
        validQuestionContentDTOList(questionContent, isTest);
        //  填充默认值
        question.setUserId(loginUser.getId());
        // 写入数据库
        boolean result = questionService.save(question);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 返回新写入的数据 id
        long newQuestionId = question.getId();
        // 如果是管理员不修改-审核状态
        if (!userService.isAdmin(loginUser)) {
            // 编辑成功修改用户审核为未审核
            test.setReviewerId(0L);
            test.setReviewStatus(0);
            test.setReviewMessage("");
            test.setReviewTime(null);
            boolean updated = testService.updateById(test);
            ThrowUtils.throwIf(!updated,ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(newQuestionId);
    }

    /**
     * 题目及题目选项校验
     *
     * @param questionContent
     * @param isTest          是否是测试类应用？
     */
    private static void validQuestionContentDTOList(List<QuestionContentDTO> questionContent, boolean isTest) {
        // 最多创建200个题目
        if (questionContent.size() > 200) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "最多创建200个题目");
        }
        // 遍历所有题目
        for (int i = 0; i < questionContent.size(); i++) {
            List<QuestionContentDTO.Option> options = questionContent.get(i).getOptions();
            // 每个题目只能有7个选项
            if (options.size() > 7) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "每个题目只能有7个选项");
            }
            String title = questionContent.get(i).getTitle();
            int questionIndex = i + 1;
            // 标题校验
            ThrowUtils.throwIf(StringUtils.isBlank(title), ErrorCode.PARAMS_ERROR, String.format("题目《%s》的标题为空", questionIndex));
            ThrowUtils.throwIf(title.length() > 2048, ErrorCode.PARAMS_ERROR, String.format("题目《%s》的标题过长", questionIndex));
            // 选项校验
            if (!options.isEmpty()) {
                for (QuestionContentDTO.Option option : options) {
                    if (StringUtils.isAnyBlank(option.getKey(), option.getValue())) {
                        throw new BusinessException(ErrorCode.PARAMS_ERROR, String.format("题目《%s》的选项<%s>为空", questionIndex, option.getKey()));
                    }
                    ThrowUtils.throwIf(option.getKey().length() > 1024, ErrorCode.PARAMS_ERROR,
                            String.format("题目《%s》的选项<%s>的key过长", questionIndex, option.getKey()));
                    ThrowUtils.throwIf(option.getValue().length() > 1024, ErrorCode.PARAMS_ERROR,
                            String.format("题目《%s》的选项<%s>的value过长", questionIndex, option.getKey()));
                    // 如果是测试类选项的score为null或""
                    if (isTest) {
                        ThrowUtils.throwIf(option.getScore() > 0, ErrorCode.PARAMS_ERROR,
                                String.format("评分类测试题目《%s》的选项<%s>的分数不能大于0", questionIndex, option.getKey()));
                        ThrowUtils.throwIf(option.getResult().isEmpty() || option.getResult().length() > 1024,
                                ErrorCode.PARAMS_ERROR, String.format("评分类测试题目《%s》的选项<%s>的result长度应该在1-1024之间", questionIndex, option.getKey()));
                    } else {
                        ThrowUtils.throwIf(StringUtils.isNotBlank(option.getResult()), ErrorCode.PARAMS_ERROR,
                                String.format("非评分类测试题目《%s》的选项<%s>的result应该为空", questionIndex, option.getKey()));
                        ThrowUtils.throwIf(option.getScore() < 0 || option.getScore() > 10000, ErrorCode.PARAMS_ERROR,
                                String.format("非评分类测试题目《%s》的选项<%s>的分数应该在0-10000之间", questionIndex, option.getKey()));
                    }
                }
            }
        }
    }

    /**
     * 删除题目
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteQuestion(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getLoginUser(request);
        long id = deleteRequest.getId();
        // 判断是否存在
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可删除
        if (!oldQuestion.getUserId().equals(user.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 操作数据库
        boolean result = questionService.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 批量删除
     *
     * @param questionIds
     * @param request
     * @return
     */
    @PostMapping("/delete/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> removeQuestionByIds(@RequestBody String[] questionIds, HttpServletRequest request) {
        // string数组转Long数组
        Long[] questionIdList = Arrays.stream(questionIds)
                .map(Long::valueOf)
                .toArray(Long[]::new);
        ThrowUtils.throwIf(questionIds.length == 0, ErrorCode.PARAMS_ERROR, "题目id列表为空");
        // 获取登录用户信息
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户未登录");
        }
        return ResultUtils.success(questionService.removeByIds(Arrays.asList(questionIdList)));
    }

    /**
     * 更新题目（仅管理员可用）
     *
     * @param questionUpdateRequest
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateQuestion(@RequestBody QuestionUpdateRequest questionUpdateRequest) {
        if (questionUpdateRequest == null || questionUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        Question question = new Question();
        List<QuestionContentDTO> questionContent = questionUpdateRequest.getQuestionContent();
        question.setQuestionContent(JSONUtil.toJsonStr(questionContent));
        BeanUtils.copyProperties(questionUpdateRequest, question);
        // 数据校验
        questionService.validQuestion(question, false);
        // 判断是否存在
        long id = questionUpdateRequest.getId();
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        // 获取测试信息
        boolean isTest = testService.isTest(testService.getById(oldQuestion.getTestId()));
        // 题目及题目选项校验
        validQuestionContentDTOList(questionContent, isTest);
        // 操作数据库
        boolean result = questionService.updateById(question);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 根据 id 获取题目（封装类）
     *
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<QuestionVO> getQuestionVOById(long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Question question = questionService.getById(id);
        ThrowUtils.throwIf(question == null, ErrorCode.NOT_FOUND_ERROR);
        // 获取封装类
        return ResultUtils.success(questionService.getQuestionVO(question, request));
    }

    /**
     * 分页获取题目列表（仅管理员可用）
     *
     * @param questionQueryRequest
     * @return
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<Question>> listQuestionByPage(@RequestBody QuestionQueryRequest questionQueryRequest) {
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        // 查询数据库
        Page<Question> questionPage = questionService.page(new Page<>(current, size),
                questionService.getQueryWrapper(questionQueryRequest));
        return ResultUtils.success(questionPage);
    }

    /**
     * 分页获取题目列表（封装类）
     *
     * @param questionQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<QuestionVO>> listQuestionVOByPage(@RequestBody QuestionQueryRequest questionQueryRequest,
                                                               HttpServletRequest request) {
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<Question> questionPage = questionService.page(new Page<>(current, size),
                questionService.getQueryWrapper(questionQueryRequest));
        // 获取封装类
        return ResultUtils.success(questionService.getQuestionVOPage(questionPage, request));
    }

    /**
     * 分页获取当前登录用户创建的题目列表
     *
     * @param questionQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/my/list/page/vo")
    public BaseResponse<Page<QuestionVO>> listMyQuestionVOByPage(@RequestBody QuestionQueryRequest questionQueryRequest,
                                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(questionQueryRequest == null, ErrorCode.PARAMS_ERROR);
        // 补充查询条件，只查询当前登录用户的数据
        User loginUser = userService.getLoginUser(request);
        questionQueryRequest.setUserId(loginUser.getId());
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Page<Question> questionPage = questionService.page(new Page<>(current, size),
                questionService.getQueryWrapper(questionQueryRequest));
        // 获取封装类
        return ResultUtils.success(questionService.getQuestionVOPage(questionPage, request));
    }

    /**
     * 编辑题目（给用户使用）
     *
     * @param questionEditRequest
     * @param request
     * @return
     */
    @PostMapping("/edit")
    public BaseResponse<Boolean> editQuestion(@RequestBody QuestionEditRequest questionEditRequest, HttpServletRequest request) {
        if (questionEditRequest == null || questionEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        //  在此处将实体类和 DTO 进行转换
        Question question = new Question();
        List<QuestionContentDTO> questionContent = questionEditRequest.getQuestionContent();
        question.setQuestionContent(JSONUtil.toJsonStr(questionContent));
        BeanUtils.copyProperties(questionEditRequest, question);
        // 数据校验
        questionService.validQuestion(question, false);
        User loginUser = userService.getLoginUser(request);

        // 判断是否存在
        long id = questionEditRequest.getId();
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        // 获取测试
        Test test = testService.getById(oldQuestion.getTestId());
        // 获取测试信息
        boolean isTest = testService.isTest(test);
        // 通过审核的测试才能添题目
        ThrowUtils.throwIf(!ReviewStatusEnum.APPROVED.equals(ReviewStatusEnum.getEnumByValue(test.getReviewStatus())),
                ErrorCode.PARAMS_ERROR, "通过审核的测试才能编辑题目");
        // 仅本人或管理员可编辑
        if (!oldQuestion.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 题目及题目选项校验
        validQuestionContentDTOList(questionContent, isTest);
        // 操作数据库
        boolean result = questionService.updateById(question);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 如果是管理员不修改-审核状态
        if (!userService.isAdmin(loginUser)) {
            // 编辑成功修改用户审核为未审核
            test.setReviewerId(0L);
            test.setReviewStatus(0);
            test.setReviewMessage("");
            test.setReviewTime(null);
            boolean updated = testService.updateById(test);
            ThrowUtils.throwIf(!updated,ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(true);
    }

    // endregion

    @Resource
    private TestAiApp testAiApp;

    @PostMapping("/ai_generate")
    public BaseResponse<List<QuestionContentDTO>> aiGenerateQuestion(@RequestBody AiGenerateQuestionRequest aiGenerateQuestionRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(aiGenerateQuestionRequest == null, ErrorCode.PARAMS_ERROR);
        // 获取参数
        Long testId = aiGenerateQuestionRequest.getTestId();
        int questionNumber = aiGenerateQuestionRequest.getQuestionNumber();
        int optionNumber = aiGenerateQuestionRequest.getOptionNumber();
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);
        // 判断是否是VIP用户
        boolean vipUser = userService.isPermissionUseAI(loginUser);
        Test test = testService.getById(testId);
        ThrowUtils.throwIf(test == null, ErrorCode.NOT_FOUND_ERROR);
        // 参数校验
        ThrowUtils.throwIf(questionNumber <= 0 || optionNumber <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(optionNumber > 7, ErrorCode.PARAMS_ERROR, "选项数量不能超过7个");
        ThrowUtils.throwIf(questionNumber > 20, ErrorCode.PARAMS_ERROR, "题目数量不能超过20个");
        // 封装 Prompt
        String userMessage = aiGenerateQuestionRequest.getGenerateQuestionUserMessage(test, questionNumber, optionNumber);
        // AI 生成 题目
        List<QuestionContentDTO> questionContentDTOS = testAiApp.AIGeneratesMultipleQuestions(userMessage, testId, loginUser.getId()); // 设置对话id为题目，每个题目一个对话
        return ResultUtils.success(questionContentDTOS);
    }

    @Resource
    private Executor vipAiExecutor;  // VIP线程池

    @GetMapping("/ai_generate/sse")
    public SseEmitter aiGenerateQuestionSSE(AiGenerateQuestionRequest aiGenerateQuestionRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(aiGenerateQuestionRequest == null, ErrorCode.PARAMS_ERROR);
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);
        Long userId = loginUser.getId();
        // 获取参数
        Long testId = aiGenerateQuestionRequest.getTestId();
        int questionNumber = aiGenerateQuestionRequest.getQuestionNumber();
        int optionNumber = aiGenerateQuestionRequest.getOptionNumber();
        // 参数校验
        ThrowUtils.throwIf(questionNumber <= 0 || optionNumber <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(optionNumber > 7, ErrorCode.PARAMS_ERROR, "选项数量不能超过7个");
        ThrowUtils.throwIf(questionNumber > 20, ErrorCode.PARAMS_ERROR, "题目数量不能超过20个");
        // 创建 SseEmitter（设置超时时间，0 表示不超时）
        SseEmitter emitter = new SseEmitter(0L);
        // 判断是否是VIP用户
        try {
            boolean vipUser = userService.isPermissionUseAI(loginUser);
        } catch (BusinessException e) {
            try {
                emitter.send(SseEmitter.event()
                        .data(Map.of("error", e.getMessage()))
                        .name("error"));
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        }

        // 获取应用信息
        Test test = testService.getById(testId);
        ThrowUtils.throwIf(test == null, ErrorCode.NOT_FOUND_ERROR);

        // 封装 Prompt
        String userMessage = aiGenerateQuestionRequest.getGenerateQuestionUserMessage(test, questionNumber, optionNumber);


        // 获取原始内容流
        Flux<String> contentFlux = testAiApp.AIGeneratesMultipleQuestionsWithStream(userMessage,testId,userId); // 将testId做为对话id

        // 在异步线程中处理流
        CompletableFuture.runAsync(() -> {


            final StringBuilder contentBuilder = new StringBuilder(); // 题目内容
            final AtomicInteger bracketCount = new AtomicInteger(0); // 括号计数器
            final AtomicBoolean isProcessing = new AtomicBoolean(false); // 处理状态标志

            try {
                contentFlux
                        .subscribeOn(Schedulers.boundedElastic()) // 在弹性线程池执行
                        .map(message -> message.replaceAll("\\s", "")) // 移除空白
                        .filter(StrUtil::isNotBlank) // 过滤空内容
                        .concatMap(message -> {
                            // 将字符串拆分为字符流
                            char[] chars = message.toCharArray();
                            return Flux.range(0, chars.length)
                                    .map(i -> chars[i]);
                        })
                        .subscribe(
                                c -> {
                                    if (c == '{') {
                                        if (bracketCount.getAndIncrement() == 0) {
                                            contentBuilder.setLength(0); // 重置构建器
                                            isProcessing.set(true); // 开始处理
                                        }
                                    }

                                    if (isProcessing.get()) {
                                        contentBuilder.append(c);
                                    }

                                    if (c == '}') {
                                        int count = bracketCount.decrementAndGet();
                                        if (count == 0) {
                                            // 获取完整 JSON 字符串
                                            String jsonContent = contentBuilder.toString();

                                            // 发送 SSE 事件
                                            try {
                                                emitter.send(SseEmitter.event()
                                                        .data(jsonContent) // 直接发送 JSON 内容
                                                        .id(UUID.randomUUID().toString())
                                                        .name("question-chunk"));
                                            } catch (IOException e) {
                                                throw new RuntimeException(e);
                                            }

                                            contentBuilder.setLength(0); // 重置构建器
                                            isProcessing.set(false); // 结束处理
                                        }
                                    }
                                },
                                error -> {
                                    // 错误处理
                                    try {
                                        emitter.send(SseEmitter.event()
                                                .data(Map.of("error", error.getMessage()))
                                                .name("error"));
                                        emitter.completeWithError(error);
                                    } catch (IOException e) {
                                        emitter.completeWithError(e);
                                    }
                                },
                                () -> {
                                    // 完成处理
                                    if (bracketCount.get() > 0) {
                                        // 处理未完成的 JSON
                                        try {
                                            emitter.send(SseEmitter.event()
                                                    .data(Map.of("error", "Incomplete JSON at end of stream"))
                                                    .name("error"));
                                        } catch (IOException e) {
                                            // 忽略发送错误
                                        }
                                    }
                                    emitter.complete();
                                }
                        );
            } catch (Exception ex) {
                try {
                    emitter.send(SseEmitter.event()
                            .data(Map.of("error", ex.getMessage()))
                            .name("error"));
                    emitter.completeWithError(ex);
                } catch (IOException e) {
                    emitter.completeWithError(e);
                }
            }
        }, vipAiExecutor);

        // 设置完成和超时回调
        emitter.onCompletion(() -> log.info("SSE completed"));
        emitter.onTimeout(() -> {
            log.warn("SSE timeout");
            emitter.complete();
        });

        return emitter;
    }
}
