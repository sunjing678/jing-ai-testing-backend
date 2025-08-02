package com.shun.testing.controller;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.code.kaptcha.Producer;
import com.shun.testing.annotation.AuthCheck;
import com.shun.testing.common.BaseResponse;
import com.shun.testing.common.DeleteRequest;
import com.shun.testing.common.ErrorCode;
import com.shun.testing.common.ResultUtils;
import com.shun.testing.constant.UserConstant;
import com.shun.testing.exception.BusinessException;
import com.shun.testing.exception.ThrowUtils;
import com.shun.testing.model.dto.user.*;
import com.shun.testing.model.entity.User;
import com.shun.testing.model.vo.CodeResponse;
import com.shun.testing.model.vo.LoginUserVO;
import com.shun.testing.model.vo.UserVO;
import com.shun.testing.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.DigestUtils;
import org.springframework.util.FastByteArrayOutputStream;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.shun.testing.constant.UserConstant.CAPTCHA_CODE_USER_KEY;
import static com.shun.testing.service.impl.UserServiceImpl.SALT;

/**
 * 用户接口
 *
 * @author shunjing
 * @from shunjing
 */
@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {

    @Resource
    private UserService userService;

   @Resource
   private StringRedisTemplate stringRedisTemplate;

    // region 登录相关

    /**
     * 用户注册
     *
     * @param userRegisterRequest
     * @return
     */
    @PostMapping("/register")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest) {
        if (userRegisterRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        if (StringUtils.isAnyBlank(userAccount, userPassword, checkPassword)) {
            return null;
        }
        long result = userService.userRegister(userAccount, userPassword, checkPassword);
        return ResultUtils.success(result);
    }

    /**
     * 用户登录
     *
     * @param userLoginRequest
     * @param request
     * @return
     */
    @PostMapping("/login")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest, HttpServletRequest request) {
        if (userLoginRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String userAccount = userLoginRequest.getUserAccount();
        String userPassword = userLoginRequest.getUserPassword();
        // 验证码的结果值
        String code = userLoginRequest.getCode();
        // 如果没有验证码结果值直接trow
        ThrowUtils.throwIf(StringUtils.isBlank(code), ErrorCode.PARAMS_ERROR, "验证码不能为空");
        // 验证码的key的uuid
        String uuid = userLoginRequest.getUuid();
        ThrowUtils.throwIf(StringUtils.isBlank(uuid), ErrorCode.PARAMS_ERROR, "验证码uuid不能为空");
        if (StringUtils.isAnyBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        LoginUserVO loginUserVO = userService.userLogin(userAccount, userPassword, request);
        // 验证码校验
        String verifyKey = CAPTCHA_CODE_USER_KEY + uuid;
        String captcha = stringRedisTemplate.opsForValue().get(verifyKey);
        ThrowUtils.throwIf(StringUtils.isBlank(captcha),ErrorCode.PARAMS_ERROR,"验证码已过期");
        ThrowUtils.throwIf(!code.equalsIgnoreCase(captcha),ErrorCode.PARAMS_ERROR,"验证码错误");
        // 验证码校验通过后登录成功删除验证码
        stringRedisTemplate.delete(verifyKey);
        return ResultUtils.success(loginUserVO);
    }



    /**
     * 用户注销
     *
     * @param request
     * @return
     */
    @PostMapping("/logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result = userService.userLogout(request);
        return ResultUtils.success(result);
    }

    /**
     * 获取当前登录用户
     *
     * @param request
     * @return
     */
    @GetMapping("/get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(user));
    }

    // endregion

    // region 增删改查

    /**
     * 创建用户
     *
     * @param userAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addUser(@RequestBody UserAddRequest userAddRequest, HttpServletRequest request) {
        if (userAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = new User();
        BeanUtils.copyProperties(userAddRequest, user);
        // 默认密码 12345678
        String defaultPassword = "12345678";
        String encryptPassword = DigestUtils.md5DigestAsHex((SALT + defaultPassword).getBytes());
        user.setUserPassword(encryptPassword);
        boolean result = userService.save(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(user.getId());
    }

    /**
     * 删除用户
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteUser(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 不能删除当前登录用户
        User loginUser = userService.getLoginUser(request);
        ThrowUtils.throwIf(loginUser == null || deleteRequest.getId().equals(loginUser.getId()),
                ErrorCode.OPERATION_ERROR, "不能删除当前登录用户");
        // 管理员不能删除管理员
        User user = userService.getById(deleteRequest.getId());
        ThrowUtils.throwIf(user == null || user.getUserRole().equals(UserConstant.ADMIN_ROLE),
                ErrorCode.OPERATION_ERROR, "不能删除管理员");
        boolean b = userService.removeById(deleteRequest.getId());
        return ResultUtils.success(b);
    }

    /**
     * 批量删除
     * @param userIds
     * @param request
     * @return
     */
    @PostMapping("/delete/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> removeUserByIds(@RequestBody String[] userIds, HttpServletRequest request)
    {
        // string数组转Long数组
        Long[] userIdList = Arrays.stream(userIds)
                .map(Long::valueOf)
                .toArray(Long[]::new);
        ThrowUtils.throwIf(userIds.length == 0, ErrorCode.PARAMS_ERROR, "用户id列表为空");
        // 获取登录用户信息
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户未登录");
        }
        // 获取登录用户id
        Long loginUserId = loginUser.getId();
        // 获取管理员id列表
        QueryWrapper<User> userQueryWrapper = new QueryWrapper<>();
        userQueryWrapper.eq("userRole", UserConstant.ADMIN_ROLE);
        List<User> userList = userService.list(userQueryWrapper);
        List<Long> adminIds = userList.stream().map(User::getId).toList();
        // 判断用户列表中是否包含管理员
        // userIds包含 id 抛异常
        for (Long userId : userIdList) {
            if (userId.equals(loginUserId))
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "不能删除当前登录用户");
            // 不能删除管理员
            if (adminIds.contains(userId)){
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "不能删除管理员");
            }
        }
        return ResultUtils.success(userService.removeByIds(Arrays.asList(userIds)));
    }
    /**
     * 更新用户
     *
     * @param userUpdateRequest
     * @param request
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest userUpdateRequest,
            HttpServletRequest request) {
        if (userUpdateRequest == null || userUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = new User();
        BeanUtils.copyProperties(userUpdateRequest, user);
        boolean result = userService.updateById(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 根据 id 获取用户（仅管理员）
     *
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<User> getUserById(long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getById(id);
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(user);
    }

    /**
     * 根据 id 获取包装类
     *
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<UserVO> getUserVOById(long id, HttpServletRequest request) {
        BaseResponse<User> response = getUserById(id, request);
        User user = response.getData();
        return ResultUtils.success(userService.getUserVO(user));
    }

    /**
     * 分页获取用户列表（仅管理员）
     *
     * @param userQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<User>> listUserByPage(@RequestBody UserQueryRequest userQueryRequest,
            HttpServletRequest request) {
        long current = userQueryRequest.getCurrent();
        long size = userQueryRequest.getPageSize();
        Page<User> userPage = userService.page(new Page<>(current, size),
                userService.getQueryWrapper(userQueryRequest));
        return ResultUtils.success(userPage);
    }

    /**
     * 分页获取用户封装列表
     *
     * @param userQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest,
            HttpServletRequest request) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long current = userQueryRequest.getCurrent();
        long size = userQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        Page<User> userPage = userService.page(new Page<>(current, size),
                userService.getQueryWrapper(userQueryRequest));
        Page<UserVO> userVOPage = new Page<>(current, size, userPage.getTotal());
        List<UserVO> userVO = userService.getUserVO(userPage.getRecords());
        userVOPage.setRecords(userVO);
        return ResultUtils.success(userVOPage);
    }

    // endregion

    /**
     * 更新个人信息
     *
     * @param userUpdateMyRequest
     * @param request
     * @return
     */
    @PostMapping("/update/my")
    public BaseResponse<Boolean> updateMyUser(@RequestBody UserUpdateMyRequest userUpdateMyRequest,
            HttpServletRequest request) {
        if (userUpdateMyRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        User user = new User();
        BeanUtils.copyProperties(userUpdateMyRequest, user);
        user.setId(loginUser.getId());
        boolean result = userService.updateById(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }
    // region 登录验证码
    @Resource(name = "captchaProducer")
    private Producer captchaProducer;

    @Resource(name = "captchaProducerMath")
    private Producer captchaProducerMath;

    /**
     * 生成验证码
     *
     * @return
     */
    @GetMapping("/captchaImage")
    public BaseResponse<CodeResponse> getCaptchaImage() {
        // 创建验证码返回对象
        CodeResponse codeResponse = new CodeResponse();
        codeResponse.setMsg("操作成功");
        codeResponse.setCode(200);
        String verifyKey = null;
        // 保存验证码信息唯一
        String uuid = IdUtil.simpleUUID();
        // 验证码Redis Key
        verifyKey =  CAPTCHA_CODE_USER_KEY + uuid;
        //
        String capStr = null, code = null;
        BufferedImage image = null;
        // 生成验证码
        // 得到一个表达式 如 3+4=?@7
        String capText = captchaProducerMath.createText();
        // 获取 3+4=? 的部分
        capStr = capText.substring(0, capText.lastIndexOf("@"));
        // 获取 7 的部分
        code = capText.substring(capText.lastIndexOf("@") + 1);
        // 生成验证码图片 3+4=?
        image = captchaProducerMath.createImage(capStr);

        // 保存验证码信息到redis-只存在2分钟
        stringRedisTemplate.opsForValue().set(verifyKey,code,2, TimeUnit.MINUTES);
        // 转换流信息写出
        FastByteArrayOutputStream os = new FastByteArrayOutputStream();
        try
        {
            // 图片转字节流
            ImageIO.write(image, "jpg", os);
        }
        catch (IOException e)
        {
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR,e.getMessage());
        }
        codeResponse.setUuid(uuid);
        // 将图片转为base64
        codeResponse.setImg(Base64.encode(os.toByteArray()));
        return ResultUtils.success(codeResponse);
    }
    // endregion
}
