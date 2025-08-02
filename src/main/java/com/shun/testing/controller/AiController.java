package com.shun.testing.controller;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.shun.testing.common.BaseResponse;
import com.shun.testing.common.DeleteRequest;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.common.ResultUtils;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.manager.ai.TestAiApp;
import com.shun.testing.memory.MySQLChatMemory;
import com.shun.testing.model.vo.HistorysRes;
import com.shun.testing.model.entity.DbChatMemory;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.enums.ChatTypeEnum;
import com.shun.testing.service.DbChatMemoryService;
import com.shun.testing.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@RestController
@RequestMapping("/ai")
@Slf4j
public class AiController {
    @Resource
    private TestAiApp testAiApp;
    @Resource
    private UserService userService;
    @Resource
    private DbChatMemoryService dbChatMemoryService;

    @Resource
    private Executor aiChatExecutor;  // VIP线程池

    @GetMapping("/my/chat/historys")
    public BaseResponse<List<HistorysRes>> getChatHistorys(HttpServletRequest request) {
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 查询历史记录- 按创建时间逆序排序
        QueryWrapper<DbChatMemory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", loginUser.getId().toString());
        queryWrapper.orderByDesc("createTime");
        List<DbChatMemory> dbChatMemoryList = dbChatMemoryService.list(queryWrapper);
        List<HistorysRes> historysResList = new ArrayList<>();
        for (DbChatMemory dbChatMemory : dbChatMemoryList) {
            HistorysRes historysRes = new HistorysRes();
            historysRes.setConversationId(dbChatMemory.getConversationId());
            if (dbChatMemory.getMessages() != null) {
                historysRes.setMessageList(MySQLChatMemory.deserializeMessages(dbChatMemory.getMessages()));
            }
            historysRes.setChatTitle(dbChatMemory.getChatTitle());
            historysRes.setChatType(dbChatMemory.getChatType());
            historysResList.add(historysRes);
        }
        return ResultUtils.success(historysResList);
    }

    @GetMapping("/getChat/history")
    public BaseResponse<HistorysRes> getChatHistory(Long conversationId, HttpServletRequest request) {
        ThrowUtils.throwIf(conversationId == null || conversationId <= 0, ErrorCode.PARAMS_ERROR, "参数错误");
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 查询历史记录
        DbChatMemory oldDbChatMemory = getOldDbChatMemory(conversationId, loginUser);
        HistorysRes historysRes = new HistorysRes();
        historysRes.setConversationId(oldDbChatMemory.getConversationId());
        if (oldDbChatMemory.getMessages() != null)
            historysRes.setMessageList(MySQLChatMemory.deserializeMessages(oldDbChatMemory.getMessages()));
        historysRes.setChatTitle(oldDbChatMemory.getChatTitle());
        historysRes.setChatType(oldDbChatMemory.getChatType());
        historysRes.setChatTime(oldDbChatMemory.getCreateTime());
        return ResultUtils.success(historysRes);
    }

    @PostMapping("/my/chat/history/delete")
    public BaseResponse<Boolean> deleteChatHistory(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        Long conversationId = deleteRequest.getId();
        ThrowUtils.throwIf(conversationId == null || conversationId <= 0, ErrorCode.PARAMS_ERROR, "参数错误");
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 删除历史记录
        QueryWrapper<DbChatMemory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", loginUser.getId().toString());
        queryWrapper.eq("conversationId", conversationId);
        boolean remove = dbChatMemoryService.remove(queryWrapper);
        ThrowUtils.throwIf(!remove, ErrorCode.PARAMS_ERROR, "删除失败");
        return ResultUtils.success(true);
    }

    @PostMapping("/edit/chatTitle")
    public BaseResponse<Boolean> editChatTitle(Long conversationId, String newChatTitle, HttpServletRequest request) {
        ThrowUtils.throwIf(conversationId == null || conversationId <= 0, ErrorCode.PARAMS_ERROR, "参数错误");
        ThrowUtils.throwIf(StrUtil.isBlank(newChatTitle), ErrorCode.PARAMS_ERROR, "参数错误");
        // 获取登录用户
        User loginUser = userService.getLoginUser(request);
        // 修改历史记录
        DbChatMemory oldDbChatMemory = getOldDbChatMemory(conversationId, loginUser);
        oldDbChatMemory.setChatTitle(newChatTitle);
        boolean update = dbChatMemoryService.updateById(oldDbChatMemory);
        ThrowUtils.throwIf(!update, ErrorCode.PARAMS_ERROR, "修改失败");
        return ResultUtils.success(true);
    }
    // 获取老的对话记录
    public @NotNull DbChatMemory getOldDbChatMemory(Long conversationId, User loginUser) {
        QueryWrapper<DbChatMemory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", loginUser.getId().toString());
        queryWrapper.eq("conversationId", conversationId);
        DbChatMemory dbChatMemory = dbChatMemoryService.getOne(queryWrapper);
        ThrowUtils.throwIf(dbChatMemory == null, ErrorCode.PARAMS_ERROR, "参数错误");
        return dbChatMemory;
    }

    /**
     * 同步调用
     *
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping("/test_ai/chat/sync")
    public String doChatWithTestAiSync(String message, Long chatId, int chatType, HttpServletRequest request) {
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(chatId == null || chatId <= 0, ErrorCode.PARAMS_ERROR);
        ChatTypeEnum enumByValue = ChatTypeEnum.getEnumByValue(chatType);
        ThrowUtils.throwIf(enumByValue == null, ErrorCode.PARAMS_ERROR);
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);

        // 判断是否是VIP用户
        boolean vipUser = userService.isPermissionUseAI(loginUser);
        // 查询是否是新对话
        try {
            getOldDbChatMemory(chatId, loginUser);
        } catch (BusinessException e) {
            // 新对话，创建新的对话
            DbChatMemory dbChatMemory = new DbChatMemory();
            dbChatMemory.setUserId(loginUser.getId().toString());
            dbChatMemory.setConversationId(chatId.toString());
            dbChatMemory.setChatTitle(message);
            dbChatMemory.setChatType(chatType);
            dbChatMemoryService.save(dbChatMemory);
        }
        String result;
        // 调用ai接口
        if (ChatTypeEnum.RAG.equals(enumByValue)) {
            result = testAiApp.doChatWithRag(message, chatId, loginUser.getId());
        } else {
            result = testAiApp.doChat(message, chatId, loginUser.getId());
        }
        return result;
    }

    /**
     * 异步调用
     *
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping("/test_ai/chat/sse/emitter")
    public SseEmitter doChatWithLoveAppSseEmitter(String message, Long chatId, int chatType, HttpServletRequest request) {
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(chatId == null || chatId <= 0, ErrorCode.PARAMS_ERROR);
        ChatTypeEnum enumByValue = ChatTypeEnum.getEnumByValue(chatType);
        ThrowUtils.throwIf(enumByValue == null, ErrorCode.PARAMS_ERROR);
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);

        // 创建SseEmitter
        SseEmitter emitter = new SseEmitter(180000L);

        // 判断是否是VIP用户
        try {
            boolean vipUser = userService.isPermissionUseAI(loginUser);
        } catch (BusinessException e) {
            try {
                emitter.send(SseEmitter.event()
                        .data(e.getMessage())
                        .name("error"));
                // 直接返回
                return emitter;
            } catch (IOException ex) {

                throw new RuntimeException(ex);
            }
        }
        // 查询是否是新对话
        try {
            getOldDbChatMemory(chatId, loginUser);
        } catch (BusinessException e) {
            // 新对话，创建新的对话
            DbChatMemory dbChatMemory = new DbChatMemory();
            dbChatMemory.setUserId(loginUser.getId().toString());
            dbChatMemory.setConversationId(chatId.toString());
            dbChatMemory.setChatTitle(message);
            dbChatMemory.setChatType(chatType);
            dbChatMemoryService.save(dbChatMemory);
        }


        CompletableFuture.runAsync(() -> {
            try {
                Flux<String> flux = (ChatTypeEnum.RAG.equals(enumByValue)) ?
                        testAiApp.doChatWithRagByStream(message, chatId, loginUser.getId()) :
                        testAiApp.doChatByStream(message, chatId, loginUser.getId());

                flux.subscribe(
                        chunk -> {
                            try {
                                // 确保每次发送都包含完整数据
                                emitter.send(SseEmitter.event()
                                        .data(chunk)
                                        .id(String.valueOf(System.currentTimeMillis())));
                            } catch (IOException e) {
                                emitter.completeWithError(e);
                            }
                        },
                        error -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .data(error.getMessage())
                                        .name("error"));
                            } catch (IOException e) {
                                log.error("Error sending error event", e);
                            }
                            emitter.complete();
                        },
                        () -> {
                            try {
                                // 关键点：发送结束标记
                                emitter.send(SseEmitter.event()
                                        .data("endData")
                                        .name("date-end"));
                            } catch (IOException e) {
                                log.error("Error sending done event", e);
                            }
                            emitter.complete();
                        }
                );
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        },aiChatExecutor);

        // 返回emitter
        return emitter;
    }

    // 通过hutool IdUtil 生成id，用于前端创建新对话记录时使用
    @GetMapping("/generate/id")
    public BaseResponse<Long> generateConversationId() {
        return ResultUtils.success(IdUtil.getSnowflakeNextId());
    }
}
