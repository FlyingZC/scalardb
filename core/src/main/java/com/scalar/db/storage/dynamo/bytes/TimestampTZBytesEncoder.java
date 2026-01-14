package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeLong;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class TimestampTZBytesEncoder implements BytesEncoder<TimestampTZColumn> { // 时间戳带时区类型的字节编码器，负责将TimestampTZColumn类型的数据编码为字节序列，用于DynamoDB存储，实现BytesEncoder接口支持线程安全
  TimestampTZBytesEncoder() {} // 私有构造函数，防止外部实例化，采用单例或工厂模式管理

  @Override
  public int encodedLength(TimestampTZColumn column, Order order) { // 计算TimestampTZColumn类型数据编码后的字节长度，参数column为待编码的列，order为排序顺序
    return 8; // 返回固定长度8字节，因为时间戳带时区类型编码后占用8字节空间
  }

  @Override
  public void encode(TimestampTZColumn column, Order order, ByteBuffer dst) { // 将TimestampTZColumn类型数据编码并写入目标ByteBuffer，参数column为待编码的列，order为排序顺序，dst为目标字节缓冲区
    assert !column.hasNullValue(); // 断言列值不为空，确保编码操作的有效性，避免空值编码异常

    long value = TimeRelatedColumnEncodingUtils.encode(column); // 使用时间相关列编码工具类将TimestampTZColumn转换为long类型的编码值，该编码值包含了时间戳和时区信息
    encodeLong(value, order, dst); // 将编码后的long值按照指定的排序顺序编码并写入目标ByteBuffer，确保DynamoDB存储时的字节序正确
  }
}
