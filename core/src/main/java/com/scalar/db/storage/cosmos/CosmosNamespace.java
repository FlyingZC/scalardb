package com.scalar.db.storage.cosmos;

import com.google.common.base.MoreObjects;
import java.util.Objects;
import javax.annotation.concurrent.Immutable;

/** An entity class to store namespace metadata in a CosmosDB container */ // 这是一个实体类，用于在CosmosDB容器中存储命名空间元数据
@Immutable
public class CosmosNamespace { // CosmosDB命名空间实体类，用于封装和存储命名空间的元数据信息，采用不可变设计确保线程安全
  private final String id; // 命名空间的唯一标识符，使用final修饰确保不可变性，代表CosmosDB中namespace的名称

  public CosmosNamespace() { // 无参构造函数，用于创建一个空的命名空间对象，id字段将被初始化为null
    this.id = null; // 将id字段设置为null，表示未初始化或空命名空间状态
  }

  public CosmosNamespace(String id) { // 带参构造函数，用于创建具有指定id的命名空间对象
    this.id = id; // 将传入的id参数赋值给成员变量id，完成命名空间标识符的初始化
  }

  public String getId() { // 获取命名空间标识符的getter方法，用于访问id字段的值
    return id; // 返回当前命名空间对象的id字段值
  }

  @Override
  public boolean equals(Object o) { // 重写Object类的equals方法，用于比较两个CosmosNamespace对象是否相等
    if (this == o) { // 首先检查两个对象引用是否指向同一个内存地址，如果是则直接返回true
      return true; // 相同引用的对象必然相等
    }
    if (!(o instanceof CosmosNamespace)) { // 检查传入的对象是否是CosmosNamespace类型的实例
      return false; // 如果类型不匹配，则两个对象不相等
    }
    CosmosNamespace that = (CosmosNamespace) o; // 将传入对象强制类型转换为CosmosNamespace类型

    return Objects.equals(id, that.id); // 使用Objects工具类比较两个对象的id字段是否相等，处理null值的情况
  }

  @Override
  public int hashCode() { // 重写Object类的hashCode方法，用于生成对象的哈希码，确保与equals方法保持一致性
    return Objects.hash(id); // 使用Objects工具类基于id字段生成哈希码，保证相等的对象具有相同的哈希码
  }

  @Override
  public String toString() { // 重写Object类的toString方法，用于生成对象的字符串表示形式，便于调试和日志输出
    return MoreObjects.toStringHelper(this).add("id", id).toString(); // 使用Guava的MoreObjects工具类构建包含id字段信息的字符串表示
  }
}
