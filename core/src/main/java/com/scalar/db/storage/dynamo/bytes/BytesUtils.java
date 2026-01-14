package com.scalar.db.storage.dynamo.bytes;

import com.scalar.db.api.Scan.Ordering.Order;
import java.nio.ByteBuffer;
import java.util.Optional;

public final class BytesUtils { // 字节工具类，为DynamoDB存储提供字节操作功能，包括字节掩码处理、字节序列的下一个/前一个值计算、以及数值类型的二进制编码，确保数据在DynamoDB中能够正确排序和比较
  private static final byte MASK = (byte) 0xff; // 掩码常量，用于字节反转操作，值为0xFF（二进制11111111），在降序排序时用于对字节进行异或操作以反转排序顺序

  private BytesUtils() {} // 私有构造函数，防止实例化，这是一个纯工具类，所有方法都是静态的

  /**
   * Masks the specified byte if DESC order.
   *
   * @param b a byte
   * @param order an order
   * @return a masked byte if DESC order, otherwise the specified byte without any processing
   */
  public static byte mask(byte b, Order order) { // 根据排序顺序对字节进行掩码处理，升序时返回原字节，降序时对字节进行反转以实现降序排序
    if (order == Order.ASC) { // 如果是升序排序
      // do nothing, just return the specified byte
      return b; // 直接返回原始字节，不做任何处理
    } else { // 如果是降序排序
      // mask the specified byte to make it descending order
      return (byte) (b ^ MASK); // 对字节与掩码0xFF进行异或操作，反转所有位，实现降序排序
    }
  }

  /**
   * Returns the closest next bytes of the specified bytes.
   *
   * @param bytes bytes
   * @return the closest next bytes of the bytes
   */
  public static Optional<ByteBuffer> getClosestNextBytes(ByteBuffer bytes) { // 获取指定字节序列的最近下一个字节序列，用于范围查询的边界计算，通过增加最后一个非0xFF字节并截断后续的0xFF来实现
    int offset = bytes.remaining(); // 获取ByteBuffer中剩余的字节数，即字节序列的长度

    if (offset == 0) { // 如果字节序列为空
      // if the bytes are empty, the next bytes are {0x00}
      return Optional.of(ByteBuffer.wrap(new byte[] {0})); // 返回包含单个0x00字节的ByteBuffer，这是空字节序列的下一个值
    }

    // search for the place where the trailing 0xFFs start
    while (offset > 0) { // 从字节序列末尾向前遍历，查找连续的0xFF字节
      if (bytes.get(offset - 1) != (byte) 0xFF) { // 如果当前位置的字节不是0xFF
        break; // 找到了第一个非0xFF字节，停止搜索
      }
      offset--; // 如果是0xFF，继续向前搜索
    }

    if (offset == 0) { // 如果所有字节都是0xFF
      // if the bytes are 0xFFFF... (only FFs) bytes value
      return Optional.empty(); // 返回空Optional，表示没有更大的字节序列存在（如0xFFFF已经是最大值）
    }

    // copy the right length of the original
    ByteBuffer newBytes = copy(bytes, offset); // 复制原始字节序列的前offset个字节到新的ByteBuffer

    // increment the last one
    newBytes.put(offset - 1, (byte) (bytes.get(offset - 1) + 1)); // 将最后一个非0xFF字节加1，得到大于原序列的最小序列

    return Optional.of(newBytes); // 返回包含最近下一个字节序列的Optional
  }

  /**
   * Returns the closest previous bytes of the specified bytes.
   *
   * @param bytes bytes
   * @return the closest previous bytes of the bytes
   */
  public static Optional<ByteBuffer> getClosestPreviousBytes(ByteBuffer bytes) { // 获取指定字节序列的最近前一个字节序列，用于范围查询的边界计算，通过减少最后一个字节或截断末尾的0x00来实现
    int length = bytes.remaining(); // 获取ByteBuffer中剩余的字节数，即字节序列的长度

    if (length == 0) { // 如果字节序列为空
      // if the bytes are empty, the previous bytes are nothing
      return Optional.empty(); // 返回空Optional，表示没有更小的字节序列存在
    }

    if (bytes.get(length - 1) == 0x00) { // 如果字节序列的最后一个字节是0x00
      // if the tail of the bytes is 0x00, cut the last byte off
      return Optional.of(copy(bytes, length - 1)); // 复制前length-1个字节，去掉末尾的0x00，得到小于原序列的最大序列
    }

    // copy the right length of the original
    ByteBuffer newBytes = copy(bytes, length); // 复制完整的原始字节序列到新的ByteBuffer

    // decrement the last one
    newBytes.put(length - 1, (byte) (bytes.get(length - 1) - 1)); // 将最后一个字节减1，得到小于原序列的最大序列

    return Optional.of(newBytes); // 返回包含最近前一个字节序列的Optional
  }

  private static ByteBuffer copy(ByteBuffer src, int length) { // 私有辅助方法，从源ByteBuffer复制指定长度的字节到新的ByteBuffer，用于创建字节序列的副本
    ByteBuffer newBytes = ByteBuffer.allocate(length); // 分配指定长度的新ByteBuffer用于存储复制的数据
    for (int i = 0; i < length; i++) { // 遍历源ByteBuffer的前length个字节
      newBytes.put(src.get()); // 从源ByteBuffer读取一个字节并写入新ByteBuffer
    }
    newBytes.flip(); // 翻转新ByteBuffer，将位置重置为0，准备读取
    return newBytes; // 返回复制好的新ByteBuffer
  }

  /**
   * Converts the specified bytebuffer to a byte array.
   *
   * @param src the source bytebuffer
   * @return a converted byte array
   */
  public static byte[] toBytes(ByteBuffer src) { // 将ByteBuffer转换为字节数组，用于在需要直接操作字节数组的场景中使用
    byte[] bytes = new byte[src.remaining()]; // 创建一个与ByteBuffer剩余长度相同的字节数组
    src.get(bytes); // 将ByteBuffer中的所有字节读取到字节数组中
    return bytes; // 返回转换后的字节数组
  }

  static void encodeLong(long value, Order order, ByteBuffer dst) { // 将long类型值编码为8个字节并写入目标ByteBuffer，通过翻转符号位实现二进制可比较性，确保数值在字节级别正确排序
    // Flip a sign bit to make it binary comparable
    dst.put(mask((byte) ((value >> 56) ^ 0x80), order)); // 处理最高字节（第56-63位），翻转符号位以实现负数排序在正数之前，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 48), order)); // 处理第7个字节（第48-55位），右移48位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 40), order)); // 处理第6个字节（第40-47位），右移40位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 32), order)); // 处理第5个字节（第32-39位），右移32位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 24), order)); // 处理第4个字节（第24-31位），右移24位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 16), order)); // 处理第3个字节（第16-23位），右移16位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 8), order)); // 处理第2个字节（第8-15位），右移8位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) value, order)); // 处理最低字节（第0-7位），直接取值，并根据排序顺序应用掩码
  }

  static void encodeInt(int value, Order order, ByteBuffer dst) { // 将int类型值编码为4个字节并写入目标ByteBuffer，通过翻转符号位实现二进制可比较性，确保数值在字节级别正确排序
    // Flip a sign bit to make it binary comparable
    dst.put(mask((byte) ((value >> 24) ^ 0x80), order)); // 处理最高字节（第24-31位），翻转符号位以实现负数排序在正数之前，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 16), order)); // 处理第3个字节（第16-23位），右移16位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) (value >> 8), order)); // 处理第2个字节（第8-15位），右移8位后取值，并根据排序顺序应用掩码
    dst.put(mask((byte) value, order)); // 处理最低字节（第0-7位），直接取值，并根据排序顺序应用掩码
  }
}
