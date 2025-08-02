package com.shun.testing.memory;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import com.shun.testing.model.entity.DbChatMemory;
import com.shun.testing.service.DbChatMemoryService;
import jakarta.annotation.Resource;
import org.objenesis.strategy.StdInstantiatorStrategy;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 自定义AI会话存储
 */
@Component
public class MySQLChatMemory implements ChatMemory {


    @Resource
    private DbChatMemoryService dbChatMemoryService;

    // 使用 ThreadLocal 确保线程安全
    private static final ThreadLocal<Kryo> kryoThreadLocal = ThreadLocal.withInitial(() -> {
        Kryo kryo = new Kryo();
        kryo.setRegistrationRequired(false);
        kryo.setInstantiatorStrategy(new StdInstantiatorStrategy());
        return kryo;
    });
    // 获取老对话信息列表,如果老对话信息列表不存在,返回空会话信息列表
    private List<Message> getOrCreateConversation(String conversationId) {
        // 查询老对话
        QueryWrapper<DbChatMemory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversationId", conversationId);
        queryWrapper.select(  "messages");
        DbChatMemory dbChatMemory = dbChatMemoryService.getOne(queryWrapper);
        // 对话信息
        List<Message> messages = new ArrayList<>();
        // 如果存在老对话，则反序列化消息列表
        if (dbChatMemory != null && dbChatMemory.getMessages() != null) {
            // 反序列化
            messages = deserializeMessages(dbChatMemory.getMessages());
        }
        // 返回对话信息
        return messages;
    }
    // 保存或更新会话
    private void saveConversation(String conversationId, List<Message> messages) {
        // 序列化消息列表为 Base64 字符串
        String serialized = serializeMessages(messages);
        DbChatMemory dbChatMemory = new DbChatMemory();
        dbChatMemory.setConversationId(conversationId);
        dbChatMemory.setMessages(serialized);
        dbChatMemoryService.saveOrUpdate(dbChatMemory);
    }

    // 序列化消息列表为 Base64 字符串
    public static String serializeMessages(List<Message> messages) {
        Kryo kryo = kryoThreadLocal.get();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             Output output = new Output(baos)) {

            kryo.writeObject(output, messages);
            output.flush();

            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize messages", e);
        }
    }

    // 从 Base64 字符串反序列化消息列表
    @SuppressWarnings("unchecked")
    public static List<Message> deserializeMessages(String serialized) {
        Kryo kryo = kryoThreadLocal.get();

        byte[] data = Base64.getDecoder().decode(serialized);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(data);
             Input input = new Input(bais)) {

            return kryo.readObject(input, ArrayList.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize messages", e);
        }
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        List<Message> messageList = getOrCreateConversation(conversationId);
        // 将新消息添加到老对话信息列表
        messageList.addAll(messages);
        // 保存新对话信息列表
        saveConversation(conversationId, messageList);
    }

    @Override
    public List<Message> get(String conversationId, int lastN) {
        List<Message> allMessages = getOrCreateConversation(conversationId);
        return allMessages.stream()
                .skip(Math.max(0, allMessages.size() - lastN))
                .collect(Collectors.toList());
    }

    @Override
    public void clear(String conversationId) {
        dbChatMemoryService.removeById(conversationId);
    }
}