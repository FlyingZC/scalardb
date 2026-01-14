package com.scalar.db.io;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * An abstraction for a column. // 列的抽象接口，定义了ScalarDB中列的基本行为
 *
 * <p>This class and its implementation classes of it are primarily for internal use. Breaking // 本类及其实现类主要用于内部使用，可能会引入破坏性变更，用户不应依赖它们
 * changes can and will be introduced to them. Users should not depend on them.
 */
public interface Column<T> extends Comparable<Column<T>> { // 列接口，支持泛型T表示值的类型，实现Comparable接口以便于列之间的比较

  /**
   * Returns the name of this {@code Column}. // 获取此列的名称
   *
   * @return the name of this {@code Column} // 返回列名
   */
  String getName(); // 获取列名的方法声明

  /**
   * Returns the value of this {@code Column}. // 获取此列的值
   *
   * @return the value of this {@code Column} // 返回列值，使用Optional包装以支持NULL值
   */
  Optional<T> getValue(); // 获取列值的方法声明，返回Optional以处理可能的NULL值

  /**
   * Creates a copy of this {@code Column} with the specified name. // 创建具有指定名称的此列副本
   *
   * @param name name of a {@code Column} // 新列的名称
   * @return a {@code Column} which has the same value // 返回具有相同值但名称不同的新列
   */
  Column<T> copyWith(String name); // 复制列并更改名称的方法声明

  /**
   * Returns the data type of this {@code Column}. // 获取此列的数据类型
   *
   * @return the data type of this {@code Column} // 返回数据类型枚举值
   */
  DataType getDataType(); // 获取列数据类型的方法声明

  /**
   * Indicates whether the value of this {@code Column} is NULL. // 指示此列的值是否为NULL
   *
   * @return whether the value of this {@code Column} is NULL // 返回true表示值为NULL，false表示非NULL
   */
  boolean hasNullValue(); // 判断列值是否为NULL的方法声明

  /**
   * Returns the BOOLEAN value of this {@code Column} as a Java boolean type. // 将此列的BOOLEAN值作为Java boolean类型返回
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法不能返回null。如果值为NULL，将返回false
   * will return false. If this doesn't work for you, either call {@link #hasNullValue()} before // 如果这不符合需求，请在调用此方法前先调用hasNullValue()，或使用getValueAsObject()
   * calling this method, or use {@link #getValueAsObject()} instead.
   *
   * @return the value of this {@code Column} // 返回列的boolean值，NULL时返回false
   */
  default boolean getBooleanValue() { // 获取布尔类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the INT value of this {@code Column} as a Java int type. // 将此列的INT值作为Java int类型返回
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法不能返回null。如果值为NULL，将返回0
   * will return 0. If this doesn't work for you, either call {@link #hasNullValue()} before // 如果这不符合需求，请在调用此方法前先调用hasNullValue()，或使用getValueAsObject()
   * calling this method, or use {@link #getValueAsObject()} instead.
   *
   * @return the value of this {@code Column} // 返回列的int值，NULL时返回0
   */
  default int getIntValue() { // 获取整数类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the BIGINT value of this {@code Column} as a Java long type. // 将此列的BIGINT值作为Java long类型返回
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法不能返回null。如果值为NULL，将返回0
   * will return 0. If this doesn't work for you, either call {@link #hasNullValue()} before // 如果这不符合需求，请在调用此方法前先调用hasNullValue()，或使用getValueAsObject()
   * calling this method, or use {@link #getValueAsObject()} instead.
   *
   * @return the value of this {@code Column} // 返回列的long值，NULL时返回0
   */
  default long getBigIntValue() { // 获取长整数类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the FLOAT value of this {@code Column} as a Java float type. // 将此列的FLOAT值作为Java float类型返回
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法不能返回null。如果值为NULL，将返回0.0
   * will return 0.0. If this doesn't work for you, either call {@link #hasNullValue()} before // 如果这不符合需求，请在调用此方法前先调用hasNullValue()，或使用getValueAsObject()
   * calling this method, or use {@link #getValueAsObject()} instead.
   *
   * @return the value of this {@code Column} // 返回列的float值，NULL时返回0.0
   */
  default float getFloatValue() { // 获取浮点类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the DOUBLE value of this {@code Column} as a Java double type. // 将此列的DOUBLE值作为Java double类型返回
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法不能返回null。如果值为NULL，将返回0.0
   * will return 0.0. If this doesn't work for you, either call {@link #hasNullValue()} before // 如果这不符合需求，请在调用此方法前先调用hasNullValue()，或使用getValueAsObject()
   * calling this method, or use {@link #getValueAsObject()} instead.
   *
   * @return the value of this {@code Column} // 返回列的double值，NULL时返回0.0
   */
  default double getDoubleValue() { // 获取双精度浮点类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the TEXT value of this {@code Column} as a Java string type. // 将此列的TEXT值作为Java String类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的String值，如果值为NULL则返回null
   */
  @Nullable
  default String getTextValue() { // 获取文本类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the BLOB value of this {@code Column} as a Java byte buffer type. // 将此列的BLOB值作为Java ByteBuffer类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的ByteBuffer值，如果值为NULL则返回null
   */
  @Nullable
  default ByteBuffer getBlobValue() { // 获取二进制大对象类型值的默认方法实现
    return getBlobValueAsByteBuffer(); // 委托给getBlobValueAsByteBuffer方法实现
  }

  /**
   * Returns the BLOB value of this {@code Column} as a Java byte buffer type. // 将此列的BLOB值作为Java ByteBuffer类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的ByteBuffer值，如果值为NULL则返回null
   */
  @Nullable
  default ByteBuffer getBlobValueAsByteBuffer() { // 获取二进制大对象类型值作为ByteBuffer的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the BLOB value of this {@code Column} as a Java byte array type. // 将此列的BLOB值作为Java byte数组类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的byte数组值，如果值为NULL则返回null
   */
  @Nullable
  default byte[] getBlobValueAsBytes() { // 获取二进制大对象类型值作为字节数组的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the DATE value of this {@code Column} as a Java LocalDate type. // 将此列的DATE值作为Java LocalDate类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的LocalDate值，如果值为NULL则返回null
   */
  @Nullable
  default LocalDate getDateValue() { // 获取日期类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the TIME value of this {@code Column} as a Java LocalTime type. // 将此列的TIME值作为Java LocalTime类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的LocalTime值，如果值为NULL则返回null
   */
  @Nullable
  default LocalTime getTimeValue() { // 获取时间类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the TIMESTAMP value of this {@code Column} as a Java LocalDateTime type. // 将此列的TIMESTAMP值作为Java LocalDateTime类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的LocalDateTime值，如果值为NULL则返回null
   */
  @Nullable
  default LocalDateTime getTimestampValue() { // 获取时间戳类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the TIMESTAMPTZ value of this {@code Column} as a Java Instant type. // 将此列的TIMESTAMPTZ值作为Java Instant类型返回
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的Instant值，如果值为NULL则返回null
   */
  @Nullable
  default Instant getTimestampTZValue() { // 获取带时区时间戳类型值的默认方法实现
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 抛出不支持操作异常，提示当前列的数据类型
  }

  /**
   * Returns the value of this {@code Column} as a Java object type. // 将此列的值作为Java对象类型返回
   *
   * <p>If the columns is a BOOLEAN type, it returns a {@code Boolean} object. If the columns is an // 如果列是BOOLEAN类型，返回Boolean对象；如果是INT类型，返回Integer对象
   * INT type, it returns an {@code Integer} object. If the columns is a BIGINT type, it returns a // 如果是BIGINT类型，返回Long对象；如果是FLOAT类型，返回Float对象
   * {@code LONG} object. If the columns is a FLOAT type, it returns a {@code FLOAT} object. If the // 如果是DOUBLE类型，返回Double对象；如果是TEXT类型，返回String对象
   * columns is a DOUBLE type, it returns a {@code DOUBLE} object. If the columns is a TEXT type, it // 如果是BLOB类型，返回ByteBuffer对象；如果是DATE类型，返回LocalDate对象
   * returns a {@code String} object. If the columns is a BLOB type, it returns a {@code ByteBuffer} // 如果是TIME类型，返回LocalTime对象；如果是TIMESTAMP类型，返回LocalDateTime对象
   * object. If the columns is a DATE type, it returns a {@code LocalDate} object. If the columns is // 如果是TIMESTAMPTZ类型，返回Instant对象
   * a TIME type, it returns a {@code LocalTime} object. If the columns is a TIMESTAMP type, it
   * returns a {@code LocalDateTime} object. If the columns is a TIMESTAMPTZ type, it returns a
   * {@code Instant} object.
   *
   * @return the value of this {@code Column}. if the value is NULL, null // 返回列的对象值，如果值为NULL则返回null
   */
  @Nullable
  Object getValueAsObject(); // 获取列值作为Java对象的抽象方法声明

  /**
   * Accepts a {@link ColumnVisitor} to be able to be traversed. // 接受ColumnVisitor以支持访问者模式遍历
   *
   * @param visitor a visitor class used for traversing {@code Column}s // 用于遍历列的访问者类实例
   */
  void accept(ColumnVisitor visitor); // 接受访问者的抽象方法声明，实现访问者设计模式
}
