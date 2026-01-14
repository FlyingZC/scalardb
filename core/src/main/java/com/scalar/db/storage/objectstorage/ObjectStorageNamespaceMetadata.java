package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ObjectStorageNamespaceMetadata { // 对象存储命名空间元数据类，用于封装命名空间的名称信息，支持JSON序列化/反序列化，使用不可变设计模式确保线程安全
  private final String name; // 命名空间名称，存储实际的命名空间标识符，使用final修饰保证不可变性

  @JsonCreator
  public ObjectStorageNamespaceMetadata(@JsonProperty("name") @Nullable String name) { // 构造函数，使用Jackson的JsonCreator注解支持从JSON反序列化创建对象，name参数通过JsonProperty注解映射JSON字段，允许传入null值
    this.name = name != null ? name : ""; // 如果传入的name不为null则使用该值，否则使用空字符串作为默认值，确保name字段始终不为null
  }

  public String getName() { // 获取命名空间名称的getter方法
    return name; // 返回存储的命名空间名称
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法用于对象相等性比较
    if (this == o) { // 首先检查是否是同一个对象引用
      return true; // 如果是同一个引用则直接返回true
    }
    if (!(o instanceof ObjectStorageNamespaceMetadata)) { // 检查传入对象是否是ObjectStorageNamespaceMetadata类型
      return false; // 如果类型不匹配则返回false
    }
    ObjectStorageNamespaceMetadata that = (ObjectStorageNamespaceMetadata) o; // 将传入对象强转为ObjectStorageNamespaceMetadata类型

    return name.equals(that.name); // 比较当前对象的name字段与传入对象的name字段是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法用于支持基于哈希的集合操作
    return Objects.hash(name); // 使用Objects.hash方法基于name字段生成哈希码，确保与equals方法的一致性
  }
}
