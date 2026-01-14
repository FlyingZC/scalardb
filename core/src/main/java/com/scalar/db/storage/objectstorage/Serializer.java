package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

public class Serializer { // 对象存储序列化工具类，负责在ObjectStorage中将Java对象序列化为JSON字符串以及将JSON字符串反序列化为Java对象
  private static final ObjectMapper mapper = new ObjectMapper(); // Jackson对象映射器，用于执行JSON与Java对象之间的序列化和反序列化操作

  static { // 静态初始化块，配置ObjectMapper的全局序列化和反序列化行为
    mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false); // 配置反序列化时忽略未知属性，避免因JSON中包含Java类中不存在的字段而导致反序列化失败
    mapper.configure(SerializationFeature.WRAP_ROOT_VALUE, false); // 配置序列化时不包装根值，直接序列化对象本身，不在JSON外层添加根节点包装
    mapper.registerModule(new JavaTimeModule()); // 注册JavaTimeModule以支持Java 8日期时间类型（如LocalDateTime、ZonedDateTime等）的序列化和反序列化
  }

  public static <T> T deserialize(String json, TypeReference<T> typeReference) { // 将JSON字符串反序列化为指定类型的Java对象，使用TypeReference支持泛型类型的反序列化
    try { // 尝试执行反序列化操作
      return mapper.readValue(json, typeReference); // 使用ObjectMapper将JSON字符串解析为TypeReference指定的Java对象类型
    } catch (Exception e) { // 捕获反序列化过程中可能出现的异常
      throw new RuntimeException("Failed to deserialize the object.", e); // 将异常包装为运行时异常抛出，提供友好的错误信息
    }
  }

  public static <T> String serialize(T object) { // 将Java对象序列化为JSON字符串，支持任意类型的对象序列化
    try { // 尝试执行序列化操作
      return mapper.writeValueAsString(object); // 使用ObjectMapper将Java对象转换为JSON字符串格式
    } catch (Exception e) { // 捕获序列化过程中可能出现的异常
      throw new RuntimeException("Failed to serialize the object.", e); // 将异常包装为运行时异常抛出，提供友好的错误信息
    }
  }
}
