package com.shun.testing.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 审核请求
 *
 * shunjing
 * @shunjing
 */
@Data
public class ReviewRequest implements Serializable {

    /**
     * id
     */
    private Long id;
    /**
     * 状态: 0-待审核 1-审核通过 2-审核不通过
     */
    private Integer ReviewStatus;
    /**
     * 审核信息
     */
    private String ReviewMessage;

    private static final long serialVersionUID = 1L;
}