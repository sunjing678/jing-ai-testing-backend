# AI在线测试平台

## 已经实现的功能

- 用户模块

  - 注册

  - 登录
  - 管理用户 - 增删改查（仅管理员可用）

- 测试模块

  - 创建测试（名称、描述、上传图片、测试类型）

  - 修改测试（用户）
  - 审核发布和下架测试（管理员）
  - 管理测式 - 增删改查（管理员）
  - 测试分享（扫码查看）

- 题目模块

  - 创建题目（名称、选项）

  - 修改题目
  - 删除题目
  - AI 生成题目

- 评分模块

  - 多种评分策略（自定义评分、AI评分）

  - 创建评分结果
  - 题目得分设置

- 回答模块

  - 提交选择

  - 回答记录
  - AI 分析总结回答

- 统计分析模块

  - 测试评分结果分析

- AI对话模块

  - 普通对话
  - RAG知识库对话

## 前端技术栈

#### Web 网页开发

- Vue 3 核心框架
- Vite 前端构建工具
- Pinia 状态管理
- Axios 请求库
- Ant Design Vue组件库
- 前端工程化：ESLint + Prettier + TypeScript
- ECharts + Vue-ECharts 可视化组件库
- **辅助工具**
  - markdown-it：Markdown 解析器。
  - dompurify：HTML 安全净化工具（防 XSS）。
  - event-source-polyfill：EventSource 的浏览器兼容支持。

## 后端技术栈

- JDK-17

- Spring Boot 3.3.12 开发框架
- 存储层：MySQL 数据库 + Redis 缓存 + 腾讯云 COS 对象存储
- MyBatis-Plus  简化 MyBatis 的使用
- Redission 分布式锁
- Caffeine 本地缓存
- ⭐️ 基于 Spring Ai Alibaba实现 AI 能力
- Hutool 工具库
- Lombok 减少Bean类样板代码
- Kryo 序列化库
- kaptcha 生成验证码图片
- knife4j 文档生成
- ⭐️ SSE 服务端推送
