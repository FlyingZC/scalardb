package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeInt;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.IntColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class IntBytesEncoder implements BytesEncoder<IntColumn> { // IntColumn类型的字节编码器，负责将整数值编码为字节序列，用于DynamoDB存储的二进制序列化，支持不同排序顺序的编码

  IntBytesEncoder() {} // 私有构造函数，防止外部实例化，采用单例模式或工厂模式管理

  @Override
  public int encodedLength(IntColumn column, Order order) { // 计算IntColumn编码后的字节长度，参数column为要编码的整型列，order为排序顺序，返回固定长度4字节
    return 4; // 返回4字节，因为Java int类型固定占用4字节
  }

  @Override
  public void encode(IntColumn column, Order order, ByteBuffer dst) { // 将IntColumn的整数值编码到ByteBuffer中，参数column为要编码的整型列，order为排序顺序，dst为目标字节缓冲区
    assert !column.hasNullValue(); // 断言列值不为null，确保编码操作的安全性

    int v = column.getIntValue(); // 从IntColumn中获取整数值
    encodeInt(v, order, dst); // 调用工具方法将整数值按照指定排序顺序编码到ByteBuffer中
  }
}
