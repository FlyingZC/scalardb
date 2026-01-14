package com.scalar.db.api;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;

/** A utility class to manipulate the operation attributes for attribute-based access control. */ // 用于操作基于属性访问控制（ABAC）的操作属性的工具类，提供读写标签的设置、清除和获取功能
public final class AbacOperationAttributes { // ABAC操作属性工具类，提供静态方法来管理操作属性中的读写标签

  private static final String OPERATION_ATTRIBUTE_PREFIX = "abac-"; // 操作属性前缀常量，用于标识ABAC相关的属性
  public static final String READ_TAG_PREFIX = OPERATION_ATTRIBUTE_PREFIX + "read-tag-"; // 读标签前缀常量，用于标识读操作相关的标签属性
  public static final String WRITE_TAG_PREFIX = OPERATION_ATTRIBUTE_PREFIX + "write-tag-"; // 写标签前缀常量，用于标识写操作相关的标签属性

  private AbacOperationAttributes() {} // 私有构造函数，防止实例化，因为这是一个纯工具类

  public static void setReadTag(Map<String, String> attributes, String policyName, String readTag) { // 为指定策略设置读标签，将策略名称和读标签存入属性映射中
    attributes.put(READ_TAG_PREFIX + policyName, readTag); // 使用读标签前缀+策略名称作为键，将读标签值存入属性映射
  }

  public static void setReadTag(
      ImmutableMap.Builder<String, String> attributesBuilder, String policyName, String readTag) { // 为指定策略设置读标签，使用ImmutableMap.Builder来构建不可变映射
    attributesBuilder.put(READ_TAG_PREFIX + policyName, readTag); // 使用读标签前缀+策略名称作为键，将读标签值添加到构建器中
  }

  public static void clearReadTag(Map<String, String> attributes, String policyName) { // 清除指定策略的读标签，从属性映射中移除对应的读标签
    attributes.remove(READ_TAG_PREFIX + policyName); // 使用读标签前缀+策略名称作为键，从属性映射中移除该读标签
  }

  public static void clearReadTags(Map<String, String> attributes) { // 清除所有策略的读标签，从属性映射中移除所有读标签相关的属性
    attributes.entrySet().removeIf(e -> e.getKey().startsWith(READ_TAG_PREFIX)); // 遍历属性映射的所有条目，移除所有键以读标签前缀开头的条目
  }

  public static void setWriteTag(
      Map<String, String> attributes, String policyName, String writeTag) { // 为指定策略设置写标签，将策略名称和写标签存入属性映射中
    attributes.put(WRITE_TAG_PREFIX + policyName, writeTag); // 使用写标签前缀+策略名称作为键，将写标签值存入属性映射
  }

  public static void setWriteTag(
      ImmutableMap.Builder<String, String> attributesBuilder, String policyName, String writeTag) { // 为指定策略设置写标签，使用ImmutableMap.Builder来构建不可变映射
    attributesBuilder.put(WRITE_TAG_PREFIX + policyName, writeTag); // 使用写标签前缀+策略名称作为键，将写标签值添加到构建器中
  }

  public static void clearWriteTag(Map<String, String> attributes, String policyName) { // 清除指定策略的写标签，从属性映射中移除对应的写标签
    attributes.remove(WRITE_TAG_PREFIX + policyName); // 使用写标签前缀+策略名称作为键，从属性映射中移除该写标签
  }

  public static void clearWriteTags(Map<String, String> attributes) { // 清除所有策略的写标签，从属性映射中移除所有写标签相关的属性
    attributes.entrySet().removeIf(e -> e.getKey().startsWith(WRITE_TAG_PREFIX)); // 遍历属性映射的所有条目，移除所有键以写标签前缀开头的条目
  }

  public static Optional<String> getReadTag(Operation operation, String policyName) { // 从操作中获取指定策略的读标签，返回Optional包装的读标签值
    return operation.getAttribute(READ_TAG_PREFIX + policyName); // 使用读标签前缀+策略名称作为键，从操作属性中获取对应的读标签值
  }

  public static Optional<String> getWriteTag(Operation operation, String policyName) { // 从操作中获取指定策略的写标签，返回Optional包装的写标签值
    return operation.getAttribute(WRITE_TAG_PREFIX + policyName); // 使用写标签前缀+策略名称作为键，从操作属性中获取对应的写标签值
  }
}