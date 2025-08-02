package com.shun.testing.mapper;

import com.shun.testing.model.analyse.TestAnswerCountDTO;
import com.shun.testing.model.analyse.TestAnswerResultCountDTO;
import com.shun.testing.model.entity.UserAnswer;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
* @author shunjing678
* @description 针对表【user_answer(用户答题记录)】的数据库操作Mapper
* @createDate 2025-07-14 16:44:51
* @Entity com.shun.testing.model.entity.UserAnswer
*/
public interface UserAnswerMapper extends BaseMapper<UserAnswer> {
    @Select("select testId, count(userId) as answerCount from user_answer " +
            "group by testId order by answerCount desc")
    List<TestAnswerCountDTO> doTestAnswerCount();

    @Select("select resultName, count(resultName) as resultCount from user_answer " +
            "where testId = #{testId} group by resultName order by resultCount desc")
    List<TestAnswerResultCountDTO> doTestAnswerResultCount(Long testId);
}




