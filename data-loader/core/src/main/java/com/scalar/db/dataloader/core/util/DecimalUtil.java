package com.scalar.db.dataloader.core.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Utils for decimal handling */
public class DecimalUtil { // 十进制数值处理工具类，提供将浮点数转换为非科学计数法格式字符串的功能，用于数据导入导出场景中处理高精度小数值

  /**
   * Convert a Double to a non-scientific formatted string
   *
   * @param doubleValue Double value
   * @return formatted double as a string
   */
  public static String convertToNonScientific(Double doubleValue) { // 将Double类型数值转换为非科学计数法格式的字符串，避免出现科学计数法表示（如1.23E+5），确保数据可读性和一致性
    return createFormatter().format(doubleValue); // 调用创建的DecimalFormat格式化器将Double值格式化为字符串
  }

  /**
   * Convert a Float to a non-scientific formatted string
   *
   * @param floatValue Float value
   * @return formatted float as a string
   */
  public static String convertToNonScientific(Float floatValue) { // 将Float类型数值转换为非科学计数法格式的字符串，避免出现科学计数法表示，确保数据可读性和一致性
    return createFormatter().format(floatValue); // 调用创建的DecimalFormat格式化器将Float值格式化为字符串
  }

  /**
   * Create a Decimal formatter
   *
   * @return decimal formatter instance
   */
  private static DecimalFormat createFormatter() { // 创建一个配置好的DecimalFormat格式化器实例，使用英语区域设置并设置最大小数位数为340以支持高精度浮点数
    DecimalFormat df = new DecimalFormat("0", DecimalFormatSymbols.getInstance(Locale.ENGLISH)); // 创建DecimalFormat对象，使用"0"模式表示强制显示所有有效数字，使用英语区域设置确保小数点为点号
    df.setMaximumFractionDigits(340); // 340 = DecimalFormat.DOUBLE_FRACTION_DIGITS // 设置最大小数位数为340，这是Java中Double类型的最大精度位数，确保不会丢失精度
    return df; // 返回配置好的DecimalFormat格式化器实例
  }
}
