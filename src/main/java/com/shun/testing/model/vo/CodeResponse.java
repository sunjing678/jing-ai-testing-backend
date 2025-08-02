package com.shun.testing.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CodeResponse implements Serializable {
    private static final long serialVersionUID = 7834460434268687792L;
    /**
     * 响应消息
     */
    private String msg;
    /**
     * 响应图片
     */
    private String img;
    /**
     * 状态码
     */
    private int code;

    /**
     * 验证码唯一id
     */
    private String uuid;
}