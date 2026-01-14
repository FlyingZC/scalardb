package com.scalar.db.dataloader.core;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * A custom {@link ObjectMapper} used for data loading operations. // 自定义的ObjectMapper，专门用于数据加载操作的JSON序列化和反序列化
 *
 * <p>This mapper is configured to: // 该映射器配置了以下特性：
 *
 * <ul>
 *   <li>Exclude {@code null} values during serialization // 在序列化过程中排除null值，避免输出不必要的JSON字段
 *   <li>Support Java 8 date/time types via {@link JavaTimeModule} // 通过JavaTimeModule支持Java 8日期时间类型，如LocalDate、LocalDateTime等
 * </ul>
 *
 * <p>It can be reused wherever consistent JSON serialization/deserialization behavior is needed. // 可以在任何需要一致JSON序列化/反序列化行为的地方复用此映射器
 */
public class DataLoaderObjectMapper extends ObjectMapper { // 继承自Jackson的ObjectMapper，实现自定义的数据加载对象映射器

  /**
   * Constructs a {@code DataLoaderObjectMapper} with default settings, including: // 构造函数，使用默认设置创建DataLoaderObjectMapper实例，包括：
   *
   * <ul>
   *   <li>{@link com.fasterxml.jackson.annotation.JsonInclude.Include#NON_NULL} to skip {@code
   *       null} values // 设置序列化包含策略为NON_NULL，跳过值为null的字段，减少JSON数据量
   *   <li>{@link JavaTimeModule} registration to handle Java 8 date/time types // 注册JavaTimeModule以处理Java 8日期时间类型，确保日期时间能正确序列化和反序列化
   * </ul>
   */
  public DataLoaderObjectMapper() { // 构造函数，初始化DataLoaderObjectMapper实例
    super(); // 调用父类ObjectMapper的构造函数，完成基础初始化
    this.setSerializationInclusion(JsonInclude.Include.NON_NULL); // 设置序列化包含策略为NON_NULL，在序列化时忽略值为null的属性，使JSON更紧凑
    this.registerModule(new JavaTimeModule()); // 注册JavaTimeModule模块，支持Java 8日期时间类型（如LocalDate、LocalDateTime、ZonedDateTime等）的自动序列化和反序列化
  }
}