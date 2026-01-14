package com.scalar.db.io;

public enum DataType { // 定义数据类型枚举，用于在scalardb中标识支持的列数据类型
  BOOLEAN, // 布尔类型，表示true或false值
  INT, // 整数类型，32位有符号整数
  BIGINT, // 长整数类型，64位有符号整数
  FLOAT, // 单精度浮点数类型
  DOUBLE, // 双精度浮点数类型
  TEXT, // 文本类型，用于存储字符串数据
  BLOB, // 二进制大对象类型，用于存储二进制数据
  DATE, // 日期类型，表示年月日
  TIME, // 时间类型，表示时分秒
  TIMESTAMP, // 时间戳类型，表示日期和时间，不带时区信息
  TIMESTAMPTZ // 带时区的时间戳类型，表示日期和时间，包含时区信息
}