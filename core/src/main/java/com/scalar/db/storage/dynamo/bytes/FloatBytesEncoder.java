package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.mask;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.FloatColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class FloatBytesEncoder implements BytesEncoder<FloatColumn> { // Float类型字节数组编码器，用于将FloatColumn转换为符合DynamoDB排序要求的字节数组，采用IEEE754浮点数位翻转技术实现正确的数值排序

  FloatBytesEncoder() {} // 私有构造函数，采用单例模式或工厂模式实例化，确保线程安全

  @Override
  public int encodedLength(FloatColumn column, Order order) { // 计算Float类型编码后的字节长度，固定返回4字节（32位浮点数标准长度）
    return 4; // IEEE754单精度浮点数占用4个字节
  }

  @Override
  public void encode(FloatColumn column, Order order, ByteBuffer dst) { // 将FloatColumn编码为字节数组并写入目标ByteBuffer，通过位翻转确保浮点数按数值大小正确排序
    assert !column.hasNullValue(); // 断言列值不为null，确保编码操作的安全性
    /*
     * The IEE754 floating point format already preserves sort ordering for positive floating point
     * numbers when the raw bytes are compared in most significant byte order.
     * Thus, we need only ensure that negative numbers sort in the exact opposite order as positive
     * numbers (so that say, negative infinity is less than negative 1), and that all negative
     * numbers compare less than any positive number. To accomplish this, we invert the sign bit of
     * all floating point numbers, and we also invert the exponent and significand bits if the
     * floating point number was negative.
     */

    // store the floating point bits into a 32-bit int
    int i = Float.floatToIntBits(column.getFloatValue()); // 将浮点数的IEEE754二进制表示转换为32位整数，以便进行位操作

    // invert the sign bit and XOR's all other bits with the sign bit itself
    i ^= ((i >> (Integer.SIZE - 1)) | Integer.MIN_VALUE); // 通过符号位右移和异或操作实现位翻转：正数翻转符号位，负数翻转所有位，确保负数小于正数且数值大小顺序正确

    dst.put(mask((byte) (i >> 24), order)) // 将转换后的32位整数的最高8位写入ByteBuffer，并应用排序掩码处理
        .put(mask((byte) (i >> 16), order)) // 将转换后的32位整数的次高8位写入ByteBuffer，并应用排序掩码处理
        .put(mask((byte) (i >> 8), order)) // 将转换后的32位整数的次低8位写入ByteBuffer，并应用排序掩码处理
        .put(mask((byte) i, order)); // 将转换后的32位整数的最低8位写入ByteBuffer，并应用排序掩码处理
  }
}
