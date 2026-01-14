package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeLong;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class TimestampBytesEncoder implements BytesEncoder<TimestampColumn> { // TimestampColumn的字节编码器，负责将时间戳类型列编码为DynamoDB可存储的字节数组，线程安全设计确保在并发环境下安全使用
  TimestampBytesEncoder() {} // 私有构造函数，限制实例化范围，通过工厂模式或依赖注入管理实例生命周期

  @Override
  public int encodedLength(TimestampColumn column, Order order) { // 计算编码后的字节长度，固定返回8字节，因为时间戳编码为long类型占8字节
    return 8; // 返回固定长度8字节，对应Java中long类型的字节大小
  }

  @Override
  public void encode(TimestampColumn column, Order order, ByteBuffer dst) { // 将TimestampColumn编码为字节数组并写入目标ByteBuffer，根据排序顺序决定字节序
    assert !column.hasNullValue(); // 断言检查确保列值不为null，避免空值编码导致的数据一致性问题

    long value = TimeRelatedColumnEncodingUtils.encode(column); // 使用工具类将时间戳列编码为long类型的数值，确保编码方式与系统其他模块一致
    encodeLong(value, order, dst); // 将编码后的long值按指定排序顺序（升序或降序）编码为字节并写入目标缓冲区
  }
}
