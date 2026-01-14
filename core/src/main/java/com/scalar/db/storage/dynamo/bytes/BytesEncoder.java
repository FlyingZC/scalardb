package com.scalar.db.storage.dynamo.bytes;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.Column;
import java.nio.ByteBuffer;

/**
 * A bytes-encoder that encodes a column to bytes while preserving the sort order.
 *
 * @param <T> the value type
 */
public interface BytesEncoder<T extends Column<?>> { // 字节编码器接口，用于将列编码为字节并保持排序顺序，泛型T继承自Column类型，表示可以编码的列类型

  /**
   * Calculates the encoded bytes length.
   *
   * @param column a column
   * @param order an order
   * @return the encoded bytes length
   */
  int encodedLength(T column, Order order); // 计算编码后的字节长度，参数column为要编码的列，order为排序顺序（升序或降序），返回编码后的字节长度

  /**
   * Encodes the column to bytes
   *
   * @param column a column
   * @param order an order
   * @param dst a ByteBuffer to write the encoded bytes
   */
  void encode(T column, Order order, ByteBuffer dst); // 将列编码为字节并写入目标ByteBuffer，参数column为要编码的列，order为排序顺序，dst为目标字节缓冲区
}
