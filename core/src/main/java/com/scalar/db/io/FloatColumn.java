package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for an FLOAT type. */ // 表示这是用于FLOAT类型的列实现
@Immutable // 标记该类为不可变对象，确保线程安全
public class FloatColumn implements Column<Float> { // FloatColumn类，实现Column接口，用于表示浮点数类型的列

  private final String name; // 列名，不可变字段，用于标识该列的名称
  private final float value; // 浮点数值，不可变字段，存储该列的实际值
  private final boolean hasNullValue; // 标记是否为空值，不可变字段，用于表示该列是否存储null值

  private FloatColumn(String name, float value) { // 私有构造函数，创建具有指定名称和值的FloatColumn实例
    this(name, value, false); // 调用三参数构造函数，hasNullValue设为false表示非空值
  }

  private FloatColumn(String name) { // 私有构造函数，创建具有指定名称的空值FloatColumn实例
    this(name, 0.0F, true); // 调用三参数构造函数，value设为0.0F，hasNullValue设为true表示空值
  }

  private FloatColumn(String name, float value, boolean hasNullValue) { // 私有构造函数，创建具有完整参数的FloatColumn实例
    this.name = Objects.requireNonNull(name); // 初始化列名，使用Objects.requireNonNull确保name不为null
    this.value = value; // 初始化浮点数值
    this.hasNullValue = hasNullValue; // 初始化空值标记
  }

  @Override // 重写接口方法
  public String getName() { // 获取列名
    return name; // 返回列名
  }

  @Override // 重写接口方法
  public Optional<Float> getValue() { // 获取可选的浮点数值
    if (hasNullValue) { // 检查是否为空值
      return Optional.empty(); // 如果是空值，返回空的Optional对象
    }
    return Optional.of(value); // 如果不是空值，返回包含实际值的Optional对象
  }

  @Override // 重写接口方法
  public float getFloatValue() { // 获取浮点数值
    return value; // 直接返回存储的浮点数值
  }

  @Override // 重写接口方法
  public FloatColumn copyWith(String name) { // 创建具有新列名的副本
    return new FloatColumn(name, value, hasNullValue); // 返回新的FloatColumn实例，使用新名称但保留原值和空值状态
  }

  @Override // 重写接口方法
  public DataType getDataType() { // 获取数据类型
    return DataType.FLOAT; // 返回FLOAT数据类型枚举值
  }

  @Override // 重写接口方法
  public boolean hasNullValue() { // 检查是否为空值
    return hasNullValue; // 返回空值标记
  }

  @Override // 重写接口方法
  @Nullable // 注解表示返回值可能为null
  public Object getValueAsObject() { // 将值作为对象返回
    if (hasNullValue) { // 检查是否为空值
      return null; // 如果是空值，返回null
    }
    return value; // 如果不是空值，返回浮点数值对象
  }

  @Override // 重写接口方法
  public int compareTo(Column<Float> o) { // 与另一个FloatColumn进行比较
    return ComparisonChain.start() // 开始比较链，提供流畅的比较API
        .compare(getName(), o.getName()) // 首先比较列名
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较空值状态，true排在前面
        .compare(getFloatValue(), o.getFloatValue()) // 最后比较浮点数值
        .result(); // 返回比较结果
  }

  @Override // 重写接口方法
  public boolean equals(Object o) { // 判断对象是否相等
    if (this == o) { // 检查是否为同一个对象引用
      return true; // 如果是同一引用，返回true
    }
    if (!(o instanceof FloatColumn)) { // 检查是否为FloatColumn类型
      return false; // 如果不是FloatColumn类型，返回false
    }
    FloatColumn that = (FloatColumn) o; // 将对象转换为FloatColumn类型
    return Float.compare(that.value, value) == 0 // 比较浮点数值是否相等
        && hasNullValue == that.hasNullValue // 比较空值标记是否相等
        && Objects.equals(name, that.name); // 比较列名是否相等
  }

  @Override // 重写接口方法
  public int hashCode() { // 计算哈希码
    return Objects.hash(name, value, hasNullValue); // 使用Objects.hash方法基于name、value和hasNullValue计算哈希码
  }

  @Override // 重写接口方法
  public void accept(ColumnVisitor visitor) { // 接受访问者模式访问
    visitor.visit(this); // 调用访问者的visit方法，传入当前FloatColumn实例
  }

  @Override // 重写接口方法
  public String toString() { // 转换为字符串表示
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类创建toString辅助器
        .add("name", name) // 添加列名字段
        .add("value", value) // 添加值字段
        .add("hasNullValue", hasNullValue) // 添加空值标记字段
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Returns a Float column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Float column instance with the specified column name and value
   */ // 工厂方法注释：返回具有指定列名和值的Float列实例
  public static FloatColumn of(String columnName, float value) { // 静态工厂方法，创建具有指定名称和值的FloatColumn
    return new FloatColumn(columnName, value); // 返回新创建的FloatColumn实例
  }

  /**
   * Returns a Float column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Float column instance with the specified column name and a null value
   */ // 工厂方法注释：返回具有指定列名和null值的Float列实例
  public static FloatColumn ofNull(String columnName) { // 静态工厂方法，创建具有指定名称和null值的FloatColumn
    return new FloatColumn(columnName); // 返回新创建的空值FloatColumn实例
  }
}
