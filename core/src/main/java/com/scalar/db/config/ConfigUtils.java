package com.scalar.db.config; // 配置工具类所在的包

import com.google.common.annotations.VisibleForTesting; // Google Guava提供的测试可见性注解
import com.google.common.base.Strings; // Google Guava提供的字符串工具类
import com.google.common.collect.ImmutableMap; // Google Guava提供的不可变Map类
import com.scalar.db.common.CoreError; // ScalarDB核心错误定义类
import java.io.File; // Java标准文件类
import java.io.IOException; // Java标准IO异常类
import java.io.UncheckedIOException; // Java标准未检查IO异常类
import java.nio.charset.StandardCharsets; // Java标准字符集类
import java.nio.file.Files; // Java NIO文件操作类
import java.util.Arrays; // Java标准数组工具类
import java.util.Properties; // Java标准属性配置类
import javax.annotation.Nullable; // 可空注解，表示参数或返回值可为null
import org.apache.commons.text.StringSubstitutor; // Apache Commons文本替换工具类
import org.apache.commons.text.lookup.StringLookupFactory; // Apache Commons字符串查找工厂类

/**
 * A utility class for retrieving configuration values from {@link Properties}. You can use
 * placeholders in the values, and they are replaced with environment variables
 * (${env:&#60;environment variable name&#62;}) or system properties (${sys:&#60;system property
 * name&#62;}). You can also specify default values in placeholders like ${sys:&#60;system property
 * name&#62;:-defaultValue}. // 配置工具类，用于从Properties对象中获取配置值，支持使用占位符引用环境变量(${env:变量名})或系统属性(${sys:属性名})，并支持默认值(${sys:属性名:-默认值})
 */
public final class ConfigUtils { // 配置工具类，提供从Properties中获取各种类型配置值的方法，支持占位符替换

  /**
   * A {@link StringSubstitutor} instance with the environment variable string lookup and system
   * property string lookup. // 字符串替换器实例，支持环境变量(${env:})和系统属性(${sys:})的占位符查找与替换
   */
  private static final StringSubstitutor stringSubstitutor = // 字符串替换器静态常量，用于解析配置中的占位符
      new StringSubstitutor( // 创建字符串替换器实例
          StringLookupFactory.INSTANCE.interpolatorStringLookup( // 使用插值器字符串查找器
              ImmutableMap.of( // 构建不可变映射，注册环境变量和系统属性的查找键
                  StringLookupFactory.KEY_ENV, // 环境变量查找键
                  StringLookupFactory.INSTANCE.environmentVariableStringLookup(), // 环境变量字符串查找器
                  StringLookupFactory.KEY_SYS, // 系统属性查找键
                  StringLookupFactory.INSTANCE.systemPropertyStringLookup()), // 系统属性字符串查找器
              StringLookupFactory.INSTANCE.nullStringLookup(), // null值查找器，用于处理未找到的键
              false)); // 不启用递归替换

  private ConfigUtils() {} // 私有构造函数，防止实例化，工具类设计模式

  @Nullable
  public static String getString( // 从Properties中获取字符串类型配置值，支持占位符替换和默认值
      Properties properties, String name, @Nullable String defaultValue) { // properties:配置属性集合，name:配置项名称，defaultValue:默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    return value; // 返回处理后的配置值
  }

  public static int getInt(Properties properties, String name, int defaultValue) { // 从Properties中获取int类型配置值，支持占位符替换和默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    try {
      return Integer.parseInt(value); // 尝试将字符串解析为整数
    } catch (NumberFormatException ignored) { // 捕获数字格式异常
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_NUMBER_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  @Nullable
  public static Integer getInt(Properties properties, String name, @Nullable Integer defaultValue) { // 从Properties中获取Integer对象类型配置值，支持占位符替换和默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    try {
      return Integer.parseInt(value); // 尝试将字符串解析为整数
    } catch (NumberFormatException ignored) { // 捕获数字格式异常
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_NUMBER_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  public static long getLong(Properties properties, String name, long defaultValue) { // 从Properties中获取long类型配置值，支持占位符替换和默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    try {
      return Long.parseLong(value); // 尝试将字符串解析为长整数
    } catch (NumberFormatException ignored) { // 捕获数字格式异常
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_NUMBER_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  @Nullable
  public static Long getLong(Properties properties, String name, @Nullable Long defaultValue) { // 从Properties中获取Long对象类型配置值，支持占位符替换和默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    try {
      return Long.parseLong(value); // 尝试将字符串解析为长整数
    } catch (NumberFormatException ignored) { // 捕获数字格式异常
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_NUMBER_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  public static boolean getBoolean(Properties properties, String name, boolean defaultValue) { // 从Properties中获取boolean类型配置值，支持占位符替换和默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    if (Boolean.TRUE.toString().equalsIgnoreCase(value) // 如果值等于"true"(不区分大小写)
        || Boolean.FALSE.toString().equalsIgnoreCase(value)) { // 或等于"false"(不区分大小写)
      return Boolean.parseBoolean(value); // 解析为布尔值
    } else {
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_BOOLEAN_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  @Nullable
  public static Boolean getBoolean( // 从Properties中获取Boolean对象类型配置值，支持占位符替换和默认值
      Properties properties, String name, @Nullable Boolean defaultValue) { // properties:配置属性集合，name:配置项名称，defaultValue:默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    if (Boolean.TRUE.toString().equalsIgnoreCase(value) // 如果值等于"true"(不区分大小写)
        || Boolean.FALSE.toString().equalsIgnoreCase(value)) { // 或等于"false"(不区分大小写)
      return Boolean.parseBoolean(value); // 解析为布尔值
    } else {
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONFIG_UTILS_INVALID_BOOLEAN_FORMAT.buildMessage(name, value)); // 使用核心错误构建错误消息
    }
  }

  @Nullable
  public static String[] getStringArray( // 从Properties中获取字符串数组类型配置值，支持占位符替换和默认值
      Properties properties, String name, @Nullable String[] defaultValue) { // properties:配置属性集合，name:配置项名称，defaultValue:默认值
    String value = trimAndReplace(properties.getProperty(name)); // 获取配置值并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(value)) { // 如果值为空或null
      return defaultValue; // 返回默认值
    }
    // Prevent escaped commas from being used as delimiters for contact points. // 防止转义的逗号被用作分隔符(用于处理联系点等包含逗号的配置)
    return Arrays.stream(value.split("\\s*(?<!\\\\),\\s*")) // 使用正则表达式按逗号分割字符串(忽略转义逗号)
        .map(s -> s.replace("\\", "")) // 移除转义字符反斜杠
        .toArray(String[]::new); // 转换为字符串数组返回
  }

  @Nullable
  public static String getStringFromFilePath( // 从Properties中获取文件路径，读取文件内容作为字符串配置值
      Properties properties, String pathName, @Nullable String defaultValue) { // properties:配置属性集合，pathName:文件路径配置项名称，defaultValue:默认值
    String path = trimAndReplace(properties.getProperty(pathName)); // 获取文件路径并去除首尾空格、替换占位符
    if (Strings.isNullOrEmpty(path)) { // 如果路径为空或null
      return defaultValue; // 返回默认值
    }
    try {
      return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8); // 读取文件所有字节并转换为UTF-8字符串返回
    } catch (IOException e) { // 捕获IO异常
      throw new UncheckedIOException( // 抛出未检查的IO异常
          CoreError.CONFIG_UTILS_READING_FILE_FAILED.buildMessage(path), e); // 使用核心错误构建错误消息
    }
  }

  @VisibleForTesting
  static String trimAndReplace(@Nullable String value) { // 测试可见方法：去除字符串首尾空格并替换占位符(环境变量和系统属性)
    if (value == null) { // 如果值为null
      return null; // 直接返回null
    }
    return stringSubstitutor.replace(value.trim()); // 去除首尾空格后使用字符串替换器替换占位符
  }
}
