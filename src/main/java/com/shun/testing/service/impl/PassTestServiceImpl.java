package com.shun.testing.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.shun.testing.model.entity.PassTest;
import com.shun.testing.service.PassTestService;
import com.shun.testing.mapper.PassTestMapper;
import org.springframework.stereotype.Service;

/**
* @author shunjing678
* @description 针对表【pass_test(通过审核的测试)】的数据库操作Service实现
* @createDate 2025-07-30 22:52:51
*/
@Service
public class PassTestServiceImpl extends ServiceImpl<PassTestMapper, PassTest>
    implements PassTestService{

}




