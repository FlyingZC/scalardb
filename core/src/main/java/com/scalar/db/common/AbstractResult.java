package com.scalar.db.common;

import com.google.common.base.MoreObjects;
import com.google.common.base.MoreObjects.ToStringHelper;
import com.google.common.base.Suppliers;
import com.scalar.db.api.Result;
import com.scalar.db.io.Column;
import com.scalar.db.io.Value;
import com.scalar.db.util.ScalarDbUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public abstract class AbstractResult implements Result { // 抽象结果类，实现了Result接口，作为ScalarDB框架中查询结果的基础抽象类，提供了通用的结果处理逻辑，包括列访问、哈希计算、相等性比较等核心功能，是所有具体结果实现（如CassandraResult、JdbcResult等）的基类

  private final Supplier<Integer> hashCode; // 延迟计算的哈希码提供者，使用Supplier接口实现惰性计算，避免在构造时立即计算哈希值，提升性能，通过Guava的Suppliers.memoize实现缓存机制确保只计算一次

  public AbstractResult() { // 构造函数，初始化AbstractResult实例，设置延迟计算的哈希码提供者
    hashCode = // 使用Guava的Suppliers.memoize创建延迟计算并缓存的哈希码提供者
        Suppliers.memoize( // memoize方法确保Supplier只执行一次，后续调用直接返回缓存结果，提升性能
            () -> { // Lambda表达式定义哈希码计算逻辑
              List<String> containedColumnNames = new ArrayList<>(getContainedColumnNames()); // 获取当前结果包含的所有列名，创建新的ArrayList副本以避免修改原始集合
              Collections.sort(containedColumnNames); // 对列名进行排序，确保不同实例在相同列值下产生相同的哈希码，满足哈希一致性要求
              Object[] values = new Object[containedColumnNames.size()]; // 创建对象数组用于存储所有列的值，数组长度与列名数量一致
              for (int i = 0; i < containedColumnNames.size(); i++) { // 遍历排序后的列名列表
                values[i] = getAsObject(containedColumnNames.get(i)); // 根据列名获取对应的列值，存储到数组中，getAsObject方法由子类实现，返回列的Java对象表示
              }
              return Objects.hash(values); // 使用Objects.hash方法计算所有列值的组合哈希码，确保相同内容的结果对象具有相同的哈希码
            });
  }

  protected void checkIfExists(String name) { // 检查指定名称的列是否存在，如果不存在则抛出IllegalArgumentException异常，这是列访问前的预检查方法，确保操作的合法性
    if (!contains(name)) { // 调用contains方法检查列是否存在，该方法由子类实现，返回布尔值表示列是否包含在结果中
      throw new IllegalArgumentException(CoreError.COLUMN_NOT_FOUND.buildMessage(name)); // 如果列不存在，构建并抛出IllegalArgumentException异常，使用CoreError枚举生成标准化的错误消息，包含列名信息便于调试
    }
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<Value<?>> getValue(String columnName) { // 获取指定列名的Value对象，返回Optional包装的结果，已标记为废弃，将在5.0.0版本移除，建议使用新的API方法
    Column<?> column = getColumns().get(columnName); // 从列集合中获取指定名称的Column对象，getColumns方法由子类实现，返回列名到Column对象的映射
    if (column == null) { // 检查列是否存在，如果为null表示该列不存在于结果中
      return Optional.empty(); // 返回空的Optional对象，表示没有找到该列的值
    } else { // 如果列存在
      return Optional.of(ScalarDbUtils.toValue(column)); // 使用ScalarDbUtils工具类将Column对象转换为Value对象，并用Optional包装后返回，toValue方法处理不同数据类型的转换逻辑
    }
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Map<String, Value<?>> getValues() { // 获取所有列的值映射，返回列名到Value对象的Map，已标记为废弃，将在5.0.0版本移除
    return getColumns().entrySet().stream() // 获取列集合的entrySet并创建流，使用Stream API进行函数式转换
        .collect(Collectors.toMap(Entry::getKey, e -> ScalarDbUtils.toValue(e.getValue()))); // 使用Collectors.toMap收集器将流转换为Map，Entry::getKey作为键，Lambda表达式将Column转换为Value作为值
  }

  @Override
  public int hashCode() { // 重写hashCode方法，返回对象的哈希码，用于HashMap、HashSet等基于哈希的集合
    return hashCode.get(); // 调用延迟计算的hashCode Supplier获取哈希码，利用缓存机制避免重复计算
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，实现Result对象的相等性比较逻辑，比较两个结果对象是否包含相同的列和相同的值
    if (o == this) { // 首先检查对象引用是否相同，如果是同一个对象实例则直接返回true，这是equals方法的优化点
      return true; // 返回true，表示对象相等
    }
    if (!(o instanceof Result)) { // 检查参数对象是否是Result接口的实例，如果不是则类型不匹配
      return false; // 返回false，表示对象不相等
    }

    Result other = (Result) o; // 将参数对象强制转换为Result类型，以便调用Result接口的方法进行比较
    if (!getContainedColumnNames().equals(other.getContainedColumnNames())) { // 比较两个结果对象包含的列名集合是否相同
      return false; // 如果列名集合不同，直接返回false，表示对象不相等
    }
    for (String containedColumnName : getContainedColumnNames()) { // 遍历所有包含的列名，逐个比较列值
      Object value = getAsObject(containedColumnName); // 获取当前对象该列的值，getAsObject方法由子类实现，返回Java对象表示
      Object otherValue = other.getAsObject(containedColumnName); // 获取比较对象该列的值
      if (value == null && otherValue == null) { // 检查两个值是否都为null，null值在数据库中表示该列没有值
        continue; // 如果都为null，则该列相等，继续比较下一列
      }
      if (value == null || otherValue == null) { // 检查是否只有一个值为null，如果有一个为null另一个不为null
        return false; // 返回false，表示该列不相等，整体对象不相等
      }
      if (!value.equals(otherValue)) { // 调用值对象的equals方法比较两个非null值是否相等
        return false; // 如果值不相等，返回false，表示整体对象不相等
      }
    }
    return true; // 所有列名和列值都相等，返回true，表示两个Result对象相等
  }

  @Override
  public String toString() { // 重写toString方法，返回对象的字符串表示，用于调试和日志输出，展示结果对象的所有列名和对应的值
    ToStringHelper toStringHelper = MoreObjects.toStringHelper(this); // 使用Guava的MoreObjects工具类创建ToStringHelper对象，辅助构建格式化的字符串输出
    getContainedColumnNames().forEach(c -> toStringHelper.add(c, getAsObject(c))); // 遍历所有列名，使用forEach方法将每个列名和对应的值添加到ToStringHelper中，add方法会格式化为"列名=值"的形式
    return toStringHelper.toString(); // 调用ToStringHelper的toString方法生成最终的字符串表示，格式类似于"AbstractResult{col1=val1, col2=val2}"
  }
}
