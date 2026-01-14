package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.scalar.db.common.CoreError;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Column} for a BIGINT type. It is for a signed integer from -2^53 to 2^53. The range is
 * determined by the numbers Double-precision floating-point format can exactly represent.
 */ // 用于BIGINT类型的Column实现类，表示有符号整数，范围从-2^53到2^53，该范围由双精度浮点数能精确表示的数值决定
@Immutable
public class BigIntColumn implements Column<Long> { // BigIntColumn类实现了Column<Long>接口，用于在ScalaDB框架中表示BIGINT类型的列数据，是不可变对象

  public static final long MAX_VALUE = 9007199254740992L; // BIGINT列允许的最大值，对应2^53，确保在双精度浮点数范围内能精确表示
  public static final long MIN_VALUE = -9007199254740992L; // BIGINT列允许的最小值，对应-2^53，确保在双精度浮点数范围内能精确表示

  private final String name; // 列名，用于标识该列在表中的名称
  private final long value; // 列的实际值，存储为long类型
  private final boolean hasNullValue; // 标识该列是否为NULL值，true表示值为NULL

  private BigIntColumn(String name, long value) { // 私有构造函数，用于创建具有指定名称和非NULL值的BigIntColumn实例
    this(name, value, false); // 调用全参数构造函数，将hasNullValue设置为false
  }

  private BigIntColumn(String name) { // 私有构造函数，用于创建具有指定名称和NULL值的BigIntColumn实例
    this(name, 0L, true); // 调用全参数构造函数，将value设置为0L，hasNullValue设置为true
  }

  private BigIntColumn(String name, long value, boolean hasNullValue) { // 私有全参数构造函数，用于创建BigIntColumn实例
    this.name = Objects.requireNonNull(name); // 校验列名不为null，否则抛出NullPointerException
    if (value < MIN_VALUE || value > MAX_VALUE) { // 检查值是否在允许的范围内
      throw new IllegalArgumentException( // 如果超出范围，抛出IllegalArgumentException
          CoreError.OUT_OF_RANGE_COLUMN_VALUE_FOR_BIGINT.buildMessage(value)); // 使用CoreError构建错误消息，包含超出的值
    }
    this.value = value; // 存储列值
    this.hasNullValue = hasNullValue; // 存储是否为NULL的标识
  }

  @Override
  public String getName() { // 获取列名的方法，实现Column接口
    return name; // 返回存储的列名
  }

  @Override
  public Optional<Long> getValue() { // 获取列值的方法，返回Optional包装的Long值，实现Column接口
    if (hasNullValue) { // 如果列值为NULL
      return Optional.empty(); // 返回空的Optional
    }
    return Optional.of(value); // 否则返回包含实际值的Optional
  }

  @Override
  public long getBigIntValue() { // 获取BIGINT类型值的方法，直接返回long值
    return value; // 返回存储的long值
  }

  @Override
  public BigIntColumn copyWith(String name) { // 复制并创建新BigIntColumn的方法，使用新的列名
    return new BigIntColumn(name, value, hasNullValue); // 创建新的BigIntColumn实例，使用新列名但保持原值和NULL状态
  }

  @Override
  public DataType getDataType() { // 获取数据类型的方法
    return DataType.BIGINT; // 返回BIGINT数据类型枚举值
  }

  @Override
  public boolean hasNullValue() { // 检查列值是否为NULL的方法
    return hasNullValue; // 返回NULL标识
  }

  @Override
  @Nullable
  public Object getValueAsObject() { // 将列值作为Object类型返回的方法，用于泛型处理
    if (hasNullValue) { // 如果列值为NULL
      return null; // 返回null对象
    }
    return value; // 否则返回long值作为Object
  }

  @Override
  public int compareTo(Column<Long> o) { // 比较两个BigIntColumn的方法，实现Comparable接口
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(getName(), o.getName()) // 首先比较列名
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较NULL状态，true优先（即NULL排在前面）
        .compare(getBigIntValue(), o.getBigIntValue()) // 最后比较实际值
        .result(); // 返回比较结果
  }

  @Override
  public boolean equals(Object o) { // 判断对象相等的方法
    if (this == o) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof BigIntColumn)) { // 如果不是BigIntColumn类型
      return false; // 返回false
    }
    BigIntColumn that = (BigIntColumn) o; // 将对象转换为BigIntColumn类型
    return value == that.value // 比较值是否相等
        && hasNullValue == that.hasNullValue // 比较NULL状态是否相等
        && Objects.equals(name, that.name); // 比较列名是否相等
  }

  @Override
  public int hashCode() { // 计算对象哈希值的方法
    return Objects.hash(name, value, hasNullValue); // 使用Objects.hash方法基于name、value和hasNullValue计算哈希值
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 接受访问者模式的方法，允许ColumnVisitor访问此列
    visitor.visit(this); // 调用访问者的visit方法，传入当前BigIntColumn实例
  }

  @Override
  public String toString() { // 将对象转换为字符串表示的方法
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects构建字符串
        .add("name", name) // 添加列名
        .add("value", value) // 添加值
        .add("hasNullValue", hasNullValue) // 添加NULL状态
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Returns a BigInt column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a BigInt column instance with the specified column name and value
   */ // 静态工厂方法，用于创建具有指定列名和值的BigIntColumn实例
  public static BigIntColumn of(String columnName, long value) { // 静态工厂方法，提供便捷的创建方式
    return new BigIntColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a BigInt column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a BigInt column instance with the specified column name and a null value
   */ // 静态工厂方法，用于创建具有指定列名和NULL值的BigIntColumn实例
  public static BigIntColumn ofNull(String columnName) { // 静态工厂方法，提供便捷的创建NULL值列的方式
    return new BigIntColumn(columnName); // 调用私有构造函数创建NULL值实例
  }
}
