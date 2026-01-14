package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.Value;
import com.scalar.db.util.ScalarDbUtils;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import javax.annotation.concurrent.Immutable;

/**
 * A conditional expression used in {@link MutationCondition}.
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class ConditionalExpression { // 条件表达式类，用于在MutationCondition中构建条件判断，封装列名、值和操作符，支持多种数据类型的条件比较操作
  private final Column<?> column; // 目标列对象，存储列名和对应的值，用于条件比较，类型为Column<?>支持多种数据类型
  private final Operator operator; // 操作符枚举，定义比较运算类型（如等于、大于、小于、LIKE等），用于构建条件表达式

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   * A conditional expression will be "{@code <columnName> <operator> <value>}".
   *
   * <p>{@code Value}'s name won't be used to create an expression, so giving anonymous {@code
   * Value} makes more sense and is more readable.
   *
   * @param columnName a name of target column
   * @param value a value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public ConditionalExpression(String columnName, Value<?> value, Operator operator) { // 已废弃的构造函数，使用列名、Value对象和操作符创建条件表达式，内部将Value转换为Column对象
    this(ScalarDbUtils.toColumn(value).copyWith(columnName), operator); // 使用工具类将Value转换为Column，并设置列名，然后调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column and operator.
   *
   * @param column a target column used to compare
   * @param operator an operator used to compare the target column
   */
  ConditionalExpression(Column<?> column, Operator operator) { // 包级构造函数，直接使用Column对象和操作符创建条件表达式，这是主要的实现方式
    this.column = column; // 初始化列对象，包含列名和值
    this.operator = operator; // 初始化操作符，定义比较类型
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param booleanValue a BOOLEAN value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, boolean booleanValue, Operator operator) { // 已废弃的构造函数，使用boolean值创建BOOLEAN类型的条件表达式
    this(BooleanColumn.of(columnName, booleanValue), operator); // 创建BooleanColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param intValue an INT value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, int intValue, Operator operator) { // 已废弃的构造函数，使用int值创建INT类型的条件表达式
    this(IntColumn.of(columnName, intValue), operator); // 创建IntColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param bigIntValue a BIGINT value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, long bigIntValue, Operator operator) { // 已废弃的构造函数，使用long值创建BIGINT类型的条件表达式
    this(BigIntColumn.of(columnName, bigIntValue), operator); // 创建BigIntColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param floatValue a FLOAT value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, float floatValue, Operator operator) { // 已废弃的构造函数，使用float值创建FLOAT类型的条件表达式
    this(FloatColumn.of(columnName, floatValue), operator); // 创建FloatColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param doubleValue a DOUBLE value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, double doubleValue, Operator operator) { // 已废弃的构造函数，使用double值创建DOUBLE类型的条件表达式
    this(DoubleColumn.of(columnName, doubleValue), operator); // 创建DoubleColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param textValue a TEXT value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, String textValue, Operator operator) { // 已废弃的构造函数，使用String值创建TEXT类型的条件表达式
    this(TextColumn.of(columnName, textValue), operator); // 创建TextColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param blobValue a BLOB value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, byte[] blobValue, Operator operator) { // 已废弃的构造函数，使用byte数组创建BLOB类型的条件表达式
    this(BlobColumn.of(columnName, blobValue), operator); // 创建BlobColumn对象并调用包级构造函数
  }

  /**
   * Constructs a {@code ConditionalExpression} with the specified column name, value and operator.
   *
   * @param columnName a name of target column
   * @param blobValue a BLOB value used to compare with the target column
   * @param operator an operator used to compare the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public ConditionalExpression(String columnName, ByteBuffer blobValue, Operator operator) { // 已废弃的构造函数，使用ByteBuffer创建BLOB类型的条件表达式
    this(BlobColumn.of(columnName, blobValue), operator); // 创建BlobColumn对象并调用包级构造函数
  }

  /**
   * Returns the column name of target column.
   *
   * @return the column name of target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public String getName() { // 已废弃的方法，返回目标列的列名
    return column.getName(); // 从Column对象中获取列名
  }

  /**
   * Returns the value used to compare with the target column.
   *
   * @return the value used to compare with the target column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public Value<?> getValue() { // 已废弃的方法，返回用于比较的值对象
    return ScalarDbUtils.toValue(column).copyWith(""); // 将Column转换为Value并设置空名称
  }

  /**
   * Returns the target column used to compare.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @return the target column
   */
  public Column<?> getColumn() { // 返回用于比较的目标列对象，主要用于内部使用，可能会有破坏性变更
    return column; // 返回Column对象
  }

  /**
   * Returns the BOOLEAN value to compare with the target column.
   *
   * @return the BOOLEAN value to compare with the target column
   */
  public boolean getBooleanValue() { // 返回BOOLEAN类型的比较值
    return column.getBooleanValue(); // 从Column对象中获取布尔值
  }

  /**
   * Returns the INT value to compare with the target column.
   *
   * @return the INT value to compare with the target column
   */
  public int getIntValue() { // 返回INT类型的比较值
    return column.getIntValue(); // 从Column对象中获取整数值
  }

  /**
   * Returns the BIGINT value to compare with the target column.
   *
   * @return the BIGINT value to compare with the target column
   */
  public long getBigIntValue() { // 返回BIGINT类型的比较值
    return column.getBigIntValue(); // 从Column对象中获取长整数值
  }

  /**
   * Returns the FLOAT value to compare with the target column.
   *
   * @return the FLOAT value to compare with the target column
   */
  public float getFloatValue() { // 返回FLOAT类型的比较值
    return column.getFloatValue(); // 从Column对象中获取浮点数值
  }

  /**
   * Returns the DOUBLE value to compare with the target column.
   *
   * @return the DOUBLE value to compare with the target column
   */
  public double getDoubleValue() { // 返回DOUBLE类型的比较值
    return column.getDoubleValue(); // 从Column对象中获取双精度浮点数值
  }

  /**
   * Returns the TEXT value to compare with the target column.
   *
   * @return the TEXT value to compare with the target column
   */
  public String getTextValue() { // 返回TEXT类型的比较值
    return column.getTextValue(); // 从Column对象中获取文本值
  }

  /**
   * Returns the BLOB value to compare with the target column as a ByteBuffer type.
   *
   * @return the BLOB value to compare with the target column as a ByteBuffer type
   */
  public ByteBuffer getBlobValue() { // 返回BLOB类型的比较值，以ByteBuffer形式
    return getBlobValueAsByteBuffer(); // 委托给getBlobValueAsByteBuffer方法
  }

  /**
   * Returns the BLOB value to compare with the target column as a ByteBuffer type.
   *
   * @return the BLOB value to compare with the target column as a ByteBuffer type
   */
  public ByteBuffer getBlobValueAsByteBuffer() { // 返回BLOB类型的比较值，以ByteBuffer形式
    return column.getBlobValueAsByteBuffer(); // 从Column对象中获取ByteBuffer形式的BLOB值
  }

  /**
   * Returns the BLOB value to compare with the target column as a byte array type.
   *
   * @return the BLOB value to compare with the target column as a byte array type
   */
  public byte[] getBlobValueAsBytes() { // 返回BLOB类型的比较值，以字节数组形式
    return column.getBlobValueAsBytes(); // 从Column对象中获取字节数组形式的BLOB值
  }

  /**
   * Returns the DATE value to compare with the target column.
   *
   * @return the DATE value to compare with the target column
   */
  public LocalDate getDateValue() { // 返回DATE类型的比较值
    return column.getDateValue(); // 从Column对象中获取LocalDate值
  }

  /**
   * Returns the TIME value to compare with the target column.
   *
   * @return the TIME value to compare with the target column
   */
  public LocalTime getTimeValue() { // 返回TIME类型的比较值
    return column.getTimeValue(); // 从Column对象中获取LocalTime值
  }

  /**
   * Returns the TIMESTAMP value to compare with the target column.
   *
   * @return the TIMESTAMP value to compare with the target column
   */
  public LocalDateTime getTimestampValue() { // 返回TIMESTAMP类型的比较值
    return column.getTimestampValue(); // 从Column对象中获取LocalDateTime值
  }

  /**
   * Returns the TIMESTAMPTZ value to compare with the target column.
   *
   * @return the TIMESTAMPTZ value to compare with the target column
   */
  public Instant getTimestampTZValue() { // 返回TIMESTAMPTZ（带时区时间戳）类型的比较值
    return column.getTimestampTZValue(); // 从Column对象中获取Instant值
  }

  /**
   * Returns the value to compare with the target column as an Object type.
   *
   * <p>If the columns is a BOOLEAN type, it returns a {@code Boolean} object. If the columns is an
   * INT type, it returns an {@code Integer} object. If the columns is a BIGINT type, it returns a
   * {@code LONG} object. If the columns is a FLOAT type, it returns a {@code FLOAT} object. If the
   * columns is a DOUBLE type, it returns a {@code DOUBLE} object. If the columns is a TEXT type, it
   * returns a {@code String} object. If the columns is a BLOB type, it returns a {@code ByteBuffer}
   * object.
   *
   * @return the value to compare with the target column as an Object type
   */
  public Object getValueAsObject() { // 返回比较值，以Object形式，根据实际类型返回对应的包装类型
    return column.getValueAsObject(); // 从Column对象中获取Object形式的值
  }

  /**
   * Returns the operator used to compare the target column.
   *
   * @return the operator used to compare the target column
   */
  public Operator getOperator() { // 返回用于比较的操作符
    return operator; // 返回操作符枚举值
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code ConditionalExpression} and
   *   <li>both instances have the same column name, value and operator.
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个ConditionalExpression对象是否相等
    if (o == this) { // 如果是同一对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof ConditionalExpression)) { // 如果对象类型不是ConditionalExpression
      return false; // 返回false
    }
    ConditionalExpression other = (ConditionalExpression) o; // 类型转换为ConditionalExpression
    return column.equals(other.column) && operator.equals(other.operator); // 比较列对象和操作符是否都相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，与equals方法保持一致
    return Objects.hash(column, operator); // 使用Objects.hash方法基于列和操作符生成哈希码
  }

  @Override
  public String toString() { // 重写toString方法，返回对象的字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串
        .add("column", column) // 添加列对象信息
        .add("operator", operator) // 添加操作符信息
        .toString(); // 构建最终的字符串
  }

  public enum Operator { // 操作符枚举，定义条件表达式中支持的所有比较运算类型
    EQ, // 等于操作符（=）
    NE, // 不等于操作符（!=或<>）
    GT, // 大于操作符（>）
    GTE, // 大于等于操作符（>=）
    LT, // 小于操作符（<）
    LTE, // 小于等于操作符（<=）
    IS_NULL, // 判断为空操作符（IS NULL）
    IS_NOT_NULL, // 判断不为空操作符（IS NOT NULL）
    LIKE, // 模糊匹配操作符（LIKE）
    NOT_LIKE, // 不模糊匹配操作符（NOT LIKE）
  }
}
