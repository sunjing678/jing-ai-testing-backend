package com.shun.testing.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Date;
import lombok.Data;

/**
 * 
 * @TableName db_chat_memory
 */
@TableName(value ="db_chat_memory")
@Data
public class DbChatMemory {

    /**
     *
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String conversationId;

    /**
     * 
     */
    private String userId;


    /**
     * 
     */
    private String messages;

    /**
     * 
     */
    private Date createTime;

    private Date updateTime;

    private Integer chatType;

    private String chatTitle;
}