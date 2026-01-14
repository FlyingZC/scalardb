package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeLong;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.BigIntColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class BigIntBytesEncoder implements BytesEncoder<BigIntColumn> { // BigInt类型字节数组编码器，用于将BigIntColumn列值编码为字节形式，在DynamoDB存储层使用，实现BytesEncoder接口，支持线程安全操作

  BigIntBytesEncoder() {} // 私有构造函数，防止外部实例化，采用单例或工厂模式管理

  @Override
  public int encodedLength(BigIntColumn column, Order order) { // 计算BigInt列值编码后的字节长度，参数column为要编码的BigInt列，参数order为排序顺序，返回固定长度8字节（64位long类型）
    return 8; // 返回固定长度8字节，因为Java的long类型占8字节
  }

  @Override
  public void encode(BigIntColumn column, Order order, ByteBuffer dst) { // 将BigInt列值编码为字节并写入目标ByteBuffer，参数column为要编码的BigInt列，参数order为排序顺序，参数dst为目标字节缓冲区
    assert !column.hasNullValue(); // 断言确保列值不为null，如果为null则抛出AssertionError，保证编码操作的合法性

    encodeLong(column.getBigIntValue(), order, dst); // 调用BytesUtils工具类的encodeLong方法，将BigInt值按照指定顺序编码并写入目标ByteBuffer，实现具体的字节编码逻辑
  }
}
