package com.shun.testing.model.vo;

import com.shun.testing.model.entity.Test;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.Date;

/**
 * 测试视图
 *
 * @author shunjing
 * @from shunjing
 */
@Data
public class TestVO implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 测试名
     */
    private String testName;

    /**
     * 测试描述
     */
    private String testDesc;

    /**
     * 测试图标
     */
    private String testIcon;

    /**
     * 测试类型（0-得分类，1-测评类）
     */
    private Integer testType;

    /**
     * 评分策略（0-自定义，1-AI）
     */
    private Integer scoringStrategy;

    /**
     * 审核状态：0-待审核, 1-通过, 2-拒绝
     */
    private Integer reviewStatus;

    /**
     * 审核信息
     */
    private String reviewMessage;

    /**
     * 审核人 id
     */
    private Long reviewerId;

    /**
     * 审核时间
     */
    private Date reviewTime;

    /**
     * 创建用户 id
     */
    private Long userId;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;



    /**
     * 创建用户信息
     */
    private UserVO user;

    /**
     * 封装类转对象
     *
     * @param testVO
     * @return
     */
    public static Test voToObj(TestVO testVO) {
        if (testVO == null) {
            return null;
        }
        Test test = new Test();
        BeanUtils.copyProperties(testVO, test);
        return test;
    }

    /**
     * 对象转封装类
     *
     * @param test
     * @return
     */
    public static TestVO objToVo(Test test) {
        if (test == null) {
            return null;
        }
        TestVO testVO = new TestVO();
        BeanUtils.copyProperties(test, testVO);
        return testVO;
    }
}
