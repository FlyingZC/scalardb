package com.scalar.db.storage.dynamo;

import java.util.Objects;

public class Namespace { // DynamoDB存储命名空间类，用于封装表名的前缀和实际名称，支持带前缀和不带前缀的命名空间表示
  private final String prefix; // 命名空间前缀字符串，用于区分不同的逻辑命名空间，可以为空字符串
  private final String name; // 命名空间的实际名称字符串，表示表或资源的标识符

  private Namespace(String prefix, String name) { // 私有构造函数，用于创建命名空间实例，确保通过工厂方法创建并验证参数
    if (prefix == null) { // 检查前缀参数是否为null
      throw new IllegalArgumentException("The prefix cannot be null"); // 如果前缀为null则抛出非法参数异常，保证数据完整性
    }
    if (name == null) { // 检查名称参数是否为null
      throw new IllegalArgumentException("The namespace name cannot be null"); // 如果名称为null则抛出非法参数异常，保证数据完整性
    }
    this.prefix = prefix; // 将验证通过的前缀参数赋值给实例变量prefix
    this.name = name; // 将验证通过的名称参数赋值给实例变量name
  }

  public static Namespace of(String prefix, String name) { // 静态工厂方法，创建带指定前缀和名称的命名空间实例
    return new Namespace(prefix, name); // 调用私有构造函数并返回新创建的Namespace对象
  }

  public static Namespace of(String name) { // 静态工厂方法重载，创建不带前缀（前缀为空字符串）的命名空间实例
    return new Namespace("", name); // 使用空字符串作为前缀调用构造函数并返回新创建的Namespace对象
  }

  public String prefixed() { // 获取带前缀的完整命名空间字符串，用于DynamoDB实际操作
    return prefix + name; // 将前缀和名称拼接后返回，形成完整的表名或资源标识
  }

  public String nonPrefixed() { // 获取不带前缀的命名空间名称，用于逻辑层面或需要原始名称的场景
    return name; // 直接返回名称部分，不包含前缀
  }

  @Override
  public String toString() { // 重写toString方法，提供对象的字符串表示
    return prefixed(); // 返回带前缀的完整命名空间字符串作为对象的字符串表示
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个Namespace对象是否相等
    if (this == o) { // 检查是否为同一个对象引用
      return true; // 如果是同一个引用则直接返回true
    }
    if (!(o instanceof Namespace)) { // 检查传入对象是否为Namespace类型
      return false; // 如果不是Namespace类型则返回false
    }
    Namespace namespace = (Namespace) o; // 将传入对象强制转换为Namespace类型
    return Objects.equals(prefix, namespace.prefix) && Objects.equals(name, namespace.name); // 比较prefix和name字段是否都相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于支持基于equals的哈希集合操作
    return Objects.hash(prefix, name); // 使用Objects.hash方法基于prefix和name字段生成哈希码
  }
}