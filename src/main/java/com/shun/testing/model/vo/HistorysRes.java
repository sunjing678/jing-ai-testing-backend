package com.shun.testing.model.vo;

import lombok.Data;
import org.springframework.ai.chat.messages.Message;

import java.util.Date;
import java.util.List;

@Data
public class HistorysRes {

    /**
     * 聊天id
     */
    private String conversationId;
    /**
     * 聊天内容
     */
    private String chatTitle;
    /**
     * 聊天记录
     */
    private List<Message> messageList;
    /**
     * 聊天类型
     */
    private Integer chatType;
    /**
     * 聊天时间
     */
    private Date chatTime;
}
