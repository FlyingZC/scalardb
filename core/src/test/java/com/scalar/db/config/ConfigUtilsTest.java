package com.scalar.db.config;

import static com.github.stefanbirkner.systemlambda.SystemLambda.withEnvironmentVariable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ConfigUtilsTest { // ConfigUtils工具类的单元测试类，用于测试配置文件解析、环境变量替换、类型转换等核心功能

  @TempDir private Path folder; // JUnit5提供的临时目录注解，用于创建测试过程中需要的临时文件，测试结束后自动清理

  private void writeToFile(File file, String content) throws IOException { // 辅助方法：将指定内容写入文件，用于测试文件路径读取功能
    BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8); // 创建缓冲写入器，使用UTF-8编码
    writer.write(content); // 将内容写入文件
    writer.close(); // 关闭写入器，释放资源
  }

  @Test
  public void getString_ShouldBehaveCorrectly() { // 测试getString方法的各种行为：正常值、前后空格、空字符串、不存在键、null默认值
    // Arrange
    Properties properties = new Properties(); // 创建Properties对象用于存储配置键值对
    properties.setProperty("name1", "value"); // 设置name1为正常值
    properties.setProperty("name2", "   value     "); // 设置name2为带前后空格的值，测试trim功能
    properties.setProperty("name3", ""); // 设置name3为空字符串，测试空值处理

    // Act Assert
    assertThat(ConfigUtils.getString(properties, "name1", "def_value")).isEqualTo("value"); // 验证正常值获取
    assertThat(ConfigUtils.getString(properties, "name2", "def_value")).isEqualTo("value"); // 验证自动trim前后空格
    assertThat(ConfigUtils.getString(properties, "name3", "def_value")).isEqualTo("def_value"); // 验证空字符串时返回默认值
    assertThat(ConfigUtils.getString(properties, "name4", "def_value")).isEqualTo("def_value"); // 验证键不存在时返回默认值
    assertThat(ConfigUtils.getString(properties, "name5", null)).isNull(); // 验证默认值为null时返回null
  }

  @Test
  public void getInt_ShouldBehaveCorrectly() { // 测试getInt方法的各种行为：正常值、前后空格、空字符串、不存在键、非法格式、null默认值
    // Arrange
    Properties properties = new Properties(); // 创建Properties对象
    properties.setProperty("name1", "100"); // 设置name1为有效整数
    properties.setProperty("name2", "   100     "); // 设置name2为带前后空格的整数
    properties.setProperty("name3", ""); // 设置name3为空字符串
    properties.setProperty("name5", "aaa"); // 设置name5为非法整数格式

    // Act Assert
    assertThat(ConfigUtils.getInt(properties, "name1", 10000)).isEqualTo(100); // 验证正常整数转换
    assertThat(ConfigUtils.getInt(properties, "name2", 10000)).isEqualTo(100); // 验证带空格的整数自动trim后转换
    assertThat(ConfigUtils.getInt(properties, "name3", 10000)).isEqualTo(10000); // 验证空字符串时返回默认值
    assertThat(ConfigUtils.getInt(properties, "name4", 10000)).isEqualTo(10000); // 验证键不存在时返回默认值
    assertThatThrownBy(() -> ConfigUtils.getInt(properties, "name5", 10000)) // 验证非法格式抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(ConfigUtils.getInt(properties, "name6", null)).isNull(); // 验证默认值为null时返回null
  }

  @Test
  public void getLong_ShouldBehaveCorrectly() { // 测试getLong方法的各种行为：正常值、前后空格、空字符串、不存在键、非法格式、null默认值
    // Arrange
    Properties properties = new Properties(); // 创建Properties对象
    properties.setProperty("name1", "100"); // 设置name1为有效长整数
    properties.setProperty("name2", "   100     "); // 设置name2为带前后空格的长整数
    properties.setProperty("name3", ""); // 设置name3为空字符串
    properties.setProperty("name5", "aaa"); // 设置name5为非法长整数格式

    // Act Assert
    assertThat(ConfigUtils.getLong(properties, "name1", 10000)).isEqualTo(100); // 验证正常长整数转换
    assertThat(ConfigUtils.getLong(properties, "name2", 10000)).isEqualTo(100); // 验证带空格的长整数自动trim后转换
    assertThat(ConfigUtils.getLong(properties, "name3", 10000)).isEqualTo(10000); // 验证空字符串时返回默认值
    assertThat(ConfigUtils.getLong(properties, "name4", 10000)).isEqualTo(10000); // 验证键不存在时返回默认值
    assertThatThrownBy(() -> ConfigUtils.getLong(properties, "name5", 10000)) // 验证非法格式抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(ConfigUtils.getLong(properties, "name6", null)).isNull(); // 验证默认值为null时返回null
  }

  @Test
  public void getBoolean_ShouldBehaveCorrectly() { // 测试getBoolean方法的各种行为：大小写true、前后空格、空字符串、不存在键、非法格式、null默认值
    // Arrange
    Properties properties = new Properties(); // 创建Properties对象
    properties.setProperty("name1", "true"); // 设置name1为小写true
    properties.setProperty("name2", "   true       "); // 设置name2为带前后空格的true
    properties.setProperty("name3", "TRUE"); // 设置name3为大写TRUE，测试大小写不敏感
    properties.setProperty("name4", ""); // 设置name4为空字符串
    properties.setProperty("name6", "aaa"); // 设置name6为非法布尔值格式

    // Act Assert
    assertThat(ConfigUtils.getBoolean(properties, "name1", false)).isEqualTo(true); // 验证小写true解析
    assertThat(ConfigUtils.getBoolean(properties, "name2", false)).isEqualTo(true); // 验证带空格的true自动trim后解析
    assertThat(ConfigUtils.getBoolean(properties, "name3", false)).isEqualTo(true); // 验证大写TRUE也能正确解析（大小写不敏感）
    assertThat(ConfigUtils.getBoolean(properties, "name4", false)).isEqualTo(false); // 验证空字符串时返回默认值false
    assertThat(ConfigUtils.getBoolean(properties, "name5", false)).isEqualTo(false); // 验证键不存在时返回默认值false
    assertThatThrownBy(() -> ConfigUtils.getBoolean(properties, "name6", false)) // 验证非法格式抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(ConfigUtils.getBoolean(properties, "name7", null)).isNull(); // 验证默认值为null时返回null
  }

  @Test
  public void getStringArray_ShouldBehaveCorrectly() { // 测试getStringArray方法的各种行为：逗号分隔、前后空格、转义逗号、空字符串、不存在键
    // Arrange
    Properties properties = new Properties(); // 创建Properties对象
    properties.setProperty("name1", "aaa,bbb,ccc"); // 设置name1为逗号分隔的字符串
    properties.setProperty("name2", "   aaa  ,  bbb,  ccc   "); // 设置name2为带前后空格的逗号分隔字符串
    properties.setProperty("name3", "aaa\\,bbb\\,ccc,ddd"); // 设置name3为包含转义逗号的字符串，测试转义功能
    properties.setProperty("name4", ""); // 设置name4为空字符串

    // Act Assert
    assertThat(ConfigUtils.getStringArray(properties, "name1", new String[] {"xxx", "yyy", "zzz"})) // 验证正常逗号分隔解析
        .isEqualTo(new String[] {"aaa", "bbb", "ccc"});
    assertThat(ConfigUtils.getStringArray(properties, "name2", new String[] {"xxx", "yyy", "zzz"})) // 验证自动trim每个元素的前后空格
        .isEqualTo(new String[] {"aaa", "bbb", "ccc"});
    assertThat(ConfigUtils.getStringArray(properties, "name3", new String[] {"xxx", "yyy", "zzz"})) // 验证转义逗号不会被当作分隔符
        .isEqualTo(new String[] {"aaa,bbb,ccc", "ddd"});
    assertThat(ConfigUtils.getStringArray(properties, "name4", new String[] {"xxx", "yyy", "zzz"})) // 验证空字符串时返回默认值
        .isEqualTo(new String[] {"xxx", "yyy", "zzz"});
    assertThat(ConfigUtils.getStringArray(properties, "name5", new String[] {"xxx", "yyy", "zzz"})) // 验证键不存在时返回默认值
        .isEqualTo(new String[] {"xxx", "yyy", "zzz"});
    assertThat(ConfigUtils.getBoolean(properties, "name6", null)).isNull(); // 验证默认值为null时返回null
  }

  @Test
  public void getStringFromFilePath_ShouldBehaveCorrectly() throws IOException { // 测试getStringFromFilePath方法：从文件路径读取文件内容作为配置值
    // Arrange
    File filePath = folder.resolve("some_file").toFile(); // 在临时目录中创建some_file文件
    writeToFile(filePath.getCanonicalFile(), "value"); // 向文件中写入内容"value"
    Properties properties = new Properties(); // 创建Properties对象
    properties.setProperty("name1", filePath.getCanonicalPath()); // 设置name1为文件的规范路径

    // Act Assert
    assertThat(ConfigUtils.getStringFromFilePath(properties, "name1", null)).isEqualTo("value"); // 验证能正确从文件路径读取文件内容
  }

  @Test
  public void trimAndReplace_ShouldBehaveCorrectly() throws Exception { // 测试trimAndReplace方法：环境变量和系统变量的替换功能，支持${env:VAR}和${sys:VAR}语法
    // Arrange
    System.setProperty("aaa", "system prop1"); // 设置系统属性aaa
    System.setProperty("bbb", "system prop2"); // 设置系统属性bbb

    // Act Assert
    withEnvironmentVariable("AAA", "env var1") // 使用SystemLambda设置环境变量AAA
        .and("BBB", "env var2") // 同时设置环境变量BBB
        .execute(
            () -> {
              assertThat(ConfigUtils.trimAndReplace("${env:AAA}")).isEqualTo("env var1"); // 验证环境变量替换：${env:AAA} -> env var1
              assertThat(ConfigUtils.trimAndReplace(" ${env:AAA}    ")).isEqualTo("env var1"); // 验证环境变量替换并自动trim前后空格
              assertThat(ConfigUtils.trimAndReplace("${env:AAA} value")) // 验证环境变量替换与其他文本拼接
                  .isEqualTo("env var1 value");
              assertThat(ConfigUtils.trimAndReplace("${env:AAA} ${env:BBB}")) // 验证多个环境变量替换
                  .isEqualTo("env var1 env var2");
              assertThat(ConfigUtils.trimAndReplace("${env:CCC}")).isEqualTo("${env:CCC}"); // 验证不存在的环境变量保持原样
              assertThat(ConfigUtils.trimAndReplace("${env:CCC:-aaa}")).isEqualTo("aaa"); // 验证环境变量不存在时使用默认值aaa
            });

    assertThat(ConfigUtils.trimAndReplace("${sys:aaa}")).isEqualTo("system prop1"); // 验证系统属性替换：${sys:aaa} -> system prop1
    assertThat(ConfigUtils.trimAndReplace(" ${sys:aaa}    ")).isEqualTo("system prop1"); // 验证系统属性替换并自动trim前后空格
    assertThat(ConfigUtils.trimAndReplace("${sys:aaa} value")).isEqualTo("system prop1 value"); // 验证系统属性替换与其他文本拼接
    assertThat(ConfigUtils.trimAndReplace("${sys:aaa} ${sys:bbb}")) // 验证多个系统属性替换
        .isEqualTo("system prop1 system prop2");
    assertThat(ConfigUtils.trimAndReplace("${sys:ccc}")).isEqualTo("${sys:ccc}"); // 验证不存在的系统属性保持原样
    assertThat(ConfigUtils.trimAndReplace("${sys:ccc:-aaa}")).isEqualTo("aaa"); // 验证系统属性不存在时使用默认值aaa
  }
}