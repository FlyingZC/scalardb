package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for an TEXT type. */ // 用于表示 TEXT 类型数据的列实现类，实现了 Column<String> 接口，使用 @Immutable 注解保证不可变性，是 ScalarDB 框架中处理文本类型数据的核心类
@Immutable // 声明该类为不可变类，确保线程安全，符合 ScalarDB 的设计原则
public class TextColumn implements Column<String> { // 文本列类，用于存储和操作 TEXT 类型的数据库列数据，实现了泛型 Column 接口

  private final String name; // 列名，使用 final 修饰确保不可变，表示数据库列的标识符
  @Nullable private final String value; // 列值，使用 @Nullable 注解允许为 null，使用 final 修饰确保不可变，存储实际的文本数据

  private TextColumn(String name, @Nullable String value) { // 私有构造函数，通过工厂方法创建实例，确保对象的正确初始化和封装性
    this.name = Objects.requireNonNull(name); // 验证列名不为 null，如果为 null 则抛出 NullPointerException，确保数据完整性
    this.value = value; // 设置列值，允许为 null，表示该列可能没有值
  }

  @Override // 重写 Column 接口的方法
  public String getName() { // 获取列名的方法
    return name; // 返回该列的名称
  }

  @Override // 重写 Column 接口的方法
  public Optional<String> getValue() { // 获取列值的方法，使用 Optional 包装以明确处理可能为 null 的情况
    return Optional.ofNullable(value); // 将可能为 null 的值转换为 Optional 对象，提供更安全的空值处理方式
  }

  @Override // 重写 Column 接口的方法
  @Nullable // 明确标注返回值可能为 null
  public String getTextValue() { // 获取文本值的方法，直接返回 String 类型的值
    return value; // 返回存储的文本值，可能为 null
  }

  @Override // 重写 Column 接口的方法
  public TextColumn copyWith(String name) { // 创建新列的方法，使用指定的列名复制当前列的值
    return new TextColumn(name, value); // 返回一个新的 TextColumn 实例，使用新的列名和当前值，保持不可变性
  }

  @Override // 重写 Column 接口的方法
  public DataType getDataType() { // 获取数据类型的方法
    return DataType.TEXT; // 返回 TEXT 数据类型，表示该列存储的是文本类型数据
  }

  @Override // 重写 Column 接口的方法
  public boolean hasNullValue() { // 检查列值是否为 null 的方法
    return value == null; // 返回 true 如果值为 null，否则返回 false
  }

  @Override // 重写 Column 接口的方法
  @Nullable // 明确标注返回值可能为 null
  public Object getValueAsObject() { // 获取对象形式值的方法，用于通用场景
    return value; // 返回存储的文本值作为 Object 类型，可能为 null
  }

  @Override // 重写 Comparable 接口的方法
  public int compareTo(Column<String> o) { // 比较两个 TextColumn 对象的方法，用于排序
    return ComparisonChain.start() // 使用 Guava 的 ComparisonChain 进行链式比较，提供优雅的比较逻辑
        .compare(getName(), o.getName()) // 首先比较列名，按列名字典序排序
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 其次比较是否为 null，null 值排在前面（即 null < 非null）
        .compare(getTextValue(), o.getTextValue(), Comparator.nullsFirst(Comparator.naturalOrder())) // 最后比较文本值，使用自然排序，null 值排在前面
        .result(); // 返回比较结果，负数表示当前对象小于参数对象，0 表示相等，正数表示大于
  }

  @Override // 重写 Object 类的方法
  public boolean equals(Object o) { // 判断两个 TextColumn 对象是否相等的方法
    if (this == o) { // 首先检查是否是同一个对象引用
      return true; // 如果是同一个引用，直接返回 true
    }
    if (!(o instanceof TextColumn)) { // 检查参数是否是 TextColumn 类型
      return false; // 如果不是 TextColumn 类型，返回 false
    }
    TextColumn that = (TextColumn) o; // 将参数转换为 TextColumn 类型
    return Objects.equals(name, that.name) && Objects.equals(value, that.value); // 比较列名和列值是否都相等
  }

  @Override // 重写 Object 类的方法
  public int hashCode() { // 计算对象哈希值的方法，用于哈希集合（如 HashMap、HashSet）
    return Objects.hash(name, value); // 使用 Objects.hash 方法基于列名和列值生成哈希码
  }

  @Override // 重写 Column 接口的方法
  public void accept(ColumnVisitor visitor) { // 访问者模式的方法，允许外部访问者处理该列对象
    visitor.visit(this); // 调用访问者的 visit 方法，将当前 TextColumn 对象传递给访问者处理
  }

  @Override // 重写 Object 类的方法
  public String toString() { // 生成对象字符串表示的方法，用于调试和日志
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用 Guava 的 MoreObjects 工具类生成包含列名和列值的字符串
  }

  /**
   * Returns a Text column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Text column instance with the specified column name and value
   */ // 工厂方法，创建具有指定列名和值的 TextColumn 实例
  public static TextColumn of(String columnName, @Nullable String value) { // 静态工厂方法，提供简洁的实例创建方式
    return new TextColumn(columnName, value); // 返回新创建的 TextColumn 实例
  }

  /**
   * Returns a Text column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Text column instance with the specified column name and a null value
   */ // 工厂方法，创建具有指定列名且值为 null 的 TextColumn 实例
  public static TextColumn ofNull(String columnName) { // 静态工厂方法，用于创建值为 null 的列
    return of(columnName, null); // 调用 of 方法，传入 null 作为值，返回值为 null 的 TextColumn 实例
  }
}
