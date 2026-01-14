package com.scalar.db.api; // 定义Result接口所在的包路径，属于ScalarDB API层

import com.scalar.db.io.Column; // 导入Column类，用于表示结果集中的列数据
import com.scalar.db.io.Key; // 导入Key类，用于表示分区键和聚簇键
import com.scalar.db.io.Value; // 导入Value类，用于表示列值的通用类型封装
import java.nio.ByteBuffer; // 导入ByteBuffer类，用于处理二进制大对象(BLOB)数据
import java.time.Instant; // 导入Instant类，用于表示带时区的时间戳(TIMESTAMPTZ)
import java.time.LocalDate; // 导入LocalDate类，用于表示日期(DATE)类型
import java.time.LocalDateTime; // 导入LocalDateTime类，用于表示时间戳(TIMESTAMP)类型
import java.time.LocalTime; // 导入LocalTime类，用于表示时间(TIME)类型
import java.util.Map; // 导入Map接口，用于存储列名到列值的映射关系
import java.util.Optional; // 导入Optional类，用于可能为空的返回值包装
import java.util.Set; // 导入Set接口，用于存储结果集中包含的列名集合
import javax.annotation.Nullable; // 导入Nullable注解，标记可能返回null的方法

/**
 * A result retrieved from the underlying storage. // 从底层存储检索到的结果集接口，封装了查询返回的数据
 *
 * @author Hiroyuki Yamada // 作者信息
 */
public interface Result { // Result接口：定义了从ScalarDB存储中检索到的结果集的标准操作方法，提供类型安全的列值访问

  /**
   * Returns the partition {@link Key} // 返回分区键，用于标识数据在存储中的物理分区位置
   *
   * @return an {@code Optional} with the partition {@code Key} // 返回包装了分区键的Optional对象，可能为空
   * @deprecated As of release 3.8.0. Will be removed in release 5.0.0 // 已废弃：自3.8.0版本起，将在5.0.0版本移除
   */
  @Deprecated // 标记该方法为已废弃，建议使用新的API
  Optional<Key> getPartitionKey(); // 获取结果集的分区键，返回Optional包装的Key对象

  /**
   * Returns the clustering {@link Key} // 返回聚簇键，用于在分区内对数据进行排序和定位
   *
   * @return an {@code Optional} with the clustering {@code Key} // 返回包装了聚簇键的Optional对象，可能为空
   * @deprecated As of release 3.8.0. Will be removed in release 5.0.0 // 已废弃：自3.8.0版本起，将在5.0.0版本移除
   */
  @Deprecated // 标记该方法为已废弃，建议使用新的API
  Optional<Key> getClusteringKey(); // 获取结果集的聚簇键，返回Optional包装的Key对象

  /**
   * Returns the {@link Value} which the specified column name is mapped to // 根据列名获取对应的Value对象
   *
   * <p>Note that if the value is NULL, it will return a {@code Value} object with a default value. // 注意：如果值为NULL，将返回包含默认值的Value对象
   *
   * @param columnName a column name of the {@code Value} // 要获取值的列名参数
   * @return an {@code Optional} with the {@code Value} // 返回包装了Value对象的Optional，可能为空
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 已废弃：自3.6.0版本起，将在5.0.0版本移除
   */
  @Deprecated // 标记该方法为已废弃，建议使用新的类型安全访问方法
  Optional<Value<?>> getValue(String columnName); // 根据列名获取Value对象，使用通配符支持任意类型

  /**
   * Returns a map of {@link Value}s // 返回包含所有列值的映射表
   *
   * <p>Note that if the value in the map is NULL, the value will be a {@code Value} object with a // 注意：如果映射表中的值为NULL，该值将是包含默认值的Value对象
   * default value.
   *
   * @return a map of {@code Value}s // 返回列名到Value对象的映射表
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 已废弃：自3.6.0版本起，将在5.0.0版本移除
   */
  @Deprecated // 标记该方法为已废弃，建议使用新的类型安全访问方法
  Map<String, Value<?>> getValues(); // 获取所有列值的映射表，键为列名，值为Value对象

  /**
   * Indicates whether the value of the specified column is NULL. // 判断指定列的值是否为NULL
   *
   * @param columnName a column name of the value // 要检查的列名参数
   * @return whether the value of the specified column is NULL // 返回true表示该列值为NULL，false表示非NULL
   */
  boolean isNull(String columnName); // 检查指定列的值是否为NULL，用于处理NULL值的判断逻辑

  /**
   * Returns the BOOLEAN value of the specified column as a Java boolean type. // 获取指定列的BOOLEAN值并转换为Java的boolean类型
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法无法返回null。如果值为NULL，将返回0（false）
   * will return 0. If this doesn't work for you, either call {@link #isNull(String)} before calling // 如果此行为不符合需求，可以在调用此方法前先调用isNull()检查，或使用getAsObject()方法
   * this method, or use {@link #getAsObject(String)} instead.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the BOOLEAN value of the specified column as a Java boolean type // 返回该列的boolean值，NULL时返回false
   */
  boolean getBoolean(String columnName); // 获取指定列的布尔值，返回Java基本类型boolean

  /**
   * Returns the INT value of the specified column as a Java int type. // 获取指定列的INT值并转换为Java的int类型
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法无法返回null。如果值为NULL，将返回0
   * will return 0. If this doesn't work for you, either call {@link #isNull(String)} before calling // 如果此行为不符合需求，可以在调用此方法前先调用isNull()检查，或使用getAsObject()方法
   * this method, or use {@link #getAsObject(String)} instead.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the INT value of the specified column as a Java int type // 返回该列的int值，NULL时返回0
   */
  int getInt(String columnName); // 获取指定列的整数值，返回Java基本类型int

  /**
   * Returns the BIGINT value of the specified column as a Java long type. // 获取指定列的BIGINT值并转换为Java的long类型
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法无法返回null。如果值为NULL，将返回0
   * will return 0. If this doesn't work for you, either call {@link #isNull(String)} before calling // 如果此行为不符合需求，可以在调用此方法前先调用isNull()检查，或使用getAsObject()方法
   * this method, or use {@link #getAsObject(String)} instead.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the BIGINT value of the specified column as a Java long type // 返回该列的long值，NULL时返回0
   */
  long getBigInt(String columnName); // 获取指定列的长整数值，返回Java基本类型long

  /**
   * Returns the FLOAT value of the specified column as a Java float type. // 获取指定列的FLOAT值并转换为Java的float类型
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法无法返回null。如果值为NULL，将返回0.0
   * will return 0.0. If this doesn't work for you, either call {@link #isNull(String)} before // 如果此行为不符合需求，可以在调用此方法前先调用isNull()检查，或使用getAsObject()方法
   * calling this method, or use {@link #getAsObject(String)} instead.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the FLOAT value of the specified column as a Java float type // 返回该列的float值，NULL时返回0.0
   */
  float getFloat(String columnName); // 获取指定列的单精度浮点值，返回Java基本类型float

  /**
   * Returns the DOUBLE value of the specified column as a Java double type. // 获取指定列的DOUBLE值并转换为Java的double类型
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it // 注意：由于方法签名限制，此方法无法返回null。如果值为NULL，将返回0.0
   * will return 0.0. If this doesn't work for you, either call {@link #isNull(String)} before // 如果此行为不符合需求，可以在调用此方法前先调用isNull()检查，或使用getAsObject()方法
   * calling this method, or use {@link #getAsObject(String)} instead.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the DOUBLE value of the specified column as a Java double type // 返回该列的double值，NULL时返回0.0
   */
  double getDouble(String columnName); // 获取指定列的双精度浮点值，返回Java基本类型double

  /**
   * Returns the TEXT value of the specified column as a Java String type. // 获取指定列的TEXT值并转换为Java的String类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the TEXT value of the specified column as a Java String type. If the value is NULL, // 返回该列的字符串值，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  String getText(String columnName); // 获取指定列的文本值，返回Java String对象，NULL时返回null

  /**
   * Returns the BLOB value of the specified column as a Java ByteBuffer type. // 获取指定列的BLOB值并转换为Java的ByteBuffer类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the BLOB value of the specified column as a Java ByteBuffer type. If the value is NULL, // 返回该列的二进制大对象，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  default ByteBuffer getBlob(String columnName) { // 默认方法：获取BLOB值为ByteBuffer类型，委托给getBlobAsByteBuffer实现
    return getBlobAsByteBuffer(columnName); // 调用getBlobAsByteBuffer方法获取ByteBuffer形式的BLOB数据
  }

  /**
   * Returns the BLOB value of the specified column as a Java ByteBuffer type. // 获取指定列的BLOB值并转换为Java的ByteBuffer类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the BLOB value of the specified column as a Java ByteBuffer type. If the value is NULL, // 返回该列的二进制大对象，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  ByteBuffer getBlobAsByteBuffer(String columnName); // 获取指定列的BLOB值，返回ByteBuffer对象，NULL时返回null

  /**
   * Returns the BLOB value of the specified column as a Java byte array type. // 获取指定列的BLOB值并转换为Java的字节数组类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the BLOB value of the specified column as a Java byte array type. If the value is NULL, // 返回该列的二进制大对象，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  byte[] getBlobAsBytes(String columnName); // 获取指定列的BLOB值，返回字节数组，NULL时返回null

  /**
   * Returns the DATE value of the specified column as a Java LocalDate type. // 获取指定列的DATE值并转换为Java的LocalDate类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the DATE value of the specified column as a Java LocalDate type. If the value is NULL, // 返回该列的日期值，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  LocalDate getDate(String columnName); // 获取指定列的日期值，返回LocalDate对象，NULL时返回null

  /**
   * Returns the TIME value of the specified column as a Java LocalTime type. // 获取指定列的TIME值并转换为Java的LocalTime类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the TIME value of the specified column as a Java LocalTime type. If the value is NULL, // 返回该列的时间值，如果值为NULL则返回null
   *     null
   */
  @Nullable // 标记该方法可能返回null
  LocalTime getTime(String columnName); // 获取指定列的时间值，返回LocalTime对象，NULL时返回null

  /**
   * Returns the TIMESTAMP value of the specified column as a Java LocalDateTime type. // 获取指定列的TIMESTAMP值并转换为Java的LocalDateTime类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the TIMESTAMP value of the specified column as a Java LocalDateTime type. If the value // 返回该列的时间戳值，如果值为NULL则返回null
   *     is NULL, null
   */
  @Nullable // 标记该方法可能返回null
  LocalDateTime getTimestamp(String columnName); // 获取指定列的时间戳值，返回LocalDateTime对象，NULL时返回null
  /**
   * Returns the TIMESTAMPTZ value of the specified column as a Java Instant type. // 获取指定列的TIMESTAMPTZ值并转换为Java的Instant类型
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the TIMESTAMPTZ value of the specified column as a Java Instant type. If the value is // 返回该列的带时区时间戳值，如果值为NULL则返回null
   *     NULL, null
   */
  @Nullable // 标记该方法可能返回null
  Instant getTimestampTZ(String columnName); // 获取指定列的带时区时间戳值，返回Instant对象，NULL时返回null

  /**
   * Returns the value of the specified column as a Java Object type. // 获取指定列的值并转换为Java的Object类型，支持所有ScalarDB数据类型
   *
   * <p>If the columns is a BOOLEAN type, it returns a {@code Boolean} object. If the columns is an // 如果列是BOOLEAN类型，返回Boolean对象；如果是INT类型，返回Integer对象
   * INT type, it returns an {@code Integer} object. If the columns is a BIGINT type, it returns a // 如果是BIGINT类型，返回Long对象；如果是FLOAT类型，返回Float对象
   * {@code LONG} object. If the columns is a FLOAT type, it returns a {@code FLOAT} object. If the // 如果是DOUBLE类型，返回Double对象；如果是TEXT类型，返回String对象
   * columns is a DOUBLE type, it returns a {@code DOUBLE} object. If the columns is a TEXT type, it // 如果是BLOB类型，返回ByteBuffer对象
   * returns a {@code String} object. If the columns is a BLOB type, it returns a {@code ByteBuffer}
   * object.
   *
   * @param columnName a column name of the value // 要获取值的列名参数
   * @return the value of the specified column as a Java Object type. If the value is NULL, null // 返回该列的值作为Object对象，支持所有ScalarDB数据类型，NULL时返回null
   */
  @Nullable // 标记该方法可能返回null
  Object getAsObject(String columnName); // 获取指定列的值作为通用Object类型，根据列类型返回对应的Java对象

  /**
   * Indicates whether it contains the specified column. // 判断结果集是否包含指定的列
   *
   * @param columnName a column name of the value // 要检查的列名参数
   * @return whether the result contains the specified column name // 返回true表示结果集包含该列，false表示不包含
   */
  boolean contains(String columnName); // 检查结果集是否包含指定列，用于避免访问不存在的列

  /**
   * Returns a set of the contained column names. // 返回结果集中包含的所有列名的集合
   *
   * @return a set of the contained column names // 返回包含所有列名的Set集合
   */
  Set<String> getContainedColumnNames(); // 获取结果集中包含的所有列名，返回Set<String>集合

  /**
   * Returns a map of {@link Column}s in this result. // 返回结果集中所有Column对象的映射表
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to // 此方法主要用于内部使用，可能会引入破坏性变更，用户不应依赖此方法
   * this method. Users should not depend on it.
   *
   * @return a map of {@code Column}s in this result // 返回列名到Column对象的映射表
   */
  Map<String, Column<?>> getColumns(); // 获取所有列的完整Column对象映射，主要用于内部实现，返回Map<String, Column<?>>
}