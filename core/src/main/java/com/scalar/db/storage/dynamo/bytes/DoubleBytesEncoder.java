package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.mask;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.DoubleColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class DoubleBytesEncoder implements BytesEncoder<DoubleColumn> { // Double类型的字节编码器，用于将DoubleColumn编码为字节序列，支持DynamoDB存储的排序需求，线程安全

  DoubleBytesEncoder() {} // 私有构造函数，防止外部实例化，采用单例或工厂模式管理

  @Override
  public int encodedLength(DoubleColumn column, Order order) { // 计算编码后的字节长度，Double类型固定为8字节
    return 8;
  }

  @Override
  public void encode(DoubleColumn column, Order order, ByteBuffer dst) { // 将DoubleColumn编码为字节序列并写入目标ByteBuffer，处理IEEE754浮点数的排序转换
    assert !column.hasNullValue(); // 断言列值不为空，确保编码的有效性
    /*
     * The IEE754 floating point format already preserves sort ordering for positive floating point
     * numbers when the raw bytes are compared in most significant byte order.
     * Thus, we need only ensure that negative numbers sort in the exact opposite order as positive
     * numbers (so that say, negative infinity is less than negative 1), and that all negative
     * numbers compare less than any positive number. To accomplish this, we invert the sign bit of
     * all floating point numbers, and we also invert the exponent and significand bits if the
     * floating point number was negative.
     */

    // store the floating point bits into a 64-bit long
    long l = Double.doubleToLongBits(column.getDoubleValue()); // 将Double值转换为IEEE754标准的64位长整型表示，保留原始位模式

    // invert the sign bit and XOR's all other bits with the sign bit itself
    l ^= ((l >> (Long.SIZE - 1)) | Long.MIN_VALUE); // 对符号位进行翻转，并根据符号位对其他位进行异或处理，确保负数在字节排序中正确排序

    dst.put(mask((byte) (l >> 56), order)) // 将第1个字节（最高字节）写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 48), order)) // 将第2个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 40), order)) // 将第3个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 32), order)) // 将第4个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 24), order)) // 将第5个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 16), order)) // 将第6个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) (l >> 8), order)) // 将第7个字节写入目标缓冲区，应用排序掩码
        .put(mask((byte) l, order)); // 将第8个字节（最低字节）写入目标缓冲区，应用排序掩码
  }
}
