package com.scalar.db.storage.dynamo;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.config.DatabaseConfig;
import java.util.Map;
import java.util.Properties;

public final class DynamoEnv { // DynamoDB环境配置工具类，为集成测试提供DynamoDB连接配置和创建选项
  private static final String PROP_DYNAMO_ENDPOINT_OVERRIDE = "scalardb.dynamo.endpoint_override"; // 系统属性名：DynamoDB端点覆盖地址，用于连接本地模拟器
  private static final String PROP_DYNAMO_REGION = "scalardb.dynamo.region"; // 系统属性名：DynamoDB区域配置
  private static final String PROP_DYNAMO_ACCESS_KEY_ID = "scalardb.dynamo.access_key_id"; // 系统属性名：DynamoDB访问密钥ID
  private static final String PROP_DYNAMO_SECRET_ACCESS_KEY = "scalardb.dynamo.secret_access_key"; // 系统属性名：DynamoDB秘密访问密钥
  private static final String PROP_DYNAMO_EMULATOR_USED = "scalardb.dynamo.emulator_used"; // 系统属性名：是否使用DynamoDB模拟器
  private static final String PROP_DYNAMO_CREATE_OPTIONS = "scalardb.dynamo.create_options"; // 系统属性名：DynamoDB表创建选项

  private static final String DEFAULT_DYNAMO_ENDPOINT_OVERRIDE = "http://localhost:8000"; // 默认DynamoDB端点：本地模拟器地址
  private static final String DEFAULT_DYNAMO_REGION = "us-west-2"; // 默认DynamoDB区域：美国西部-2
  private static final String DEFAULT_DYNAMO_ACCESS_KEY_ID = "fakeMyKeyId"; // 默认访问密钥ID：模拟器使用的假密钥
  private static final String DEFAULT_DYNAMO_SECRET_ACCESS_KEY = "fakeSecretAccessKey"; // 默认秘密访问密钥：模拟器使用的假密钥
  private static final String DEFAULT_DYNAMO_EMULATOR_USED = "true"; // 默认是否使用模拟器：true表示使用本地模拟器

  private static final ImmutableMap<String, String> DEFAULT_DYNAMO_CREATE_OPTIONS = // 默认DynamoDB表创建选项：禁用自动扩展和备份
      ImmutableMap.of(DynamoAdmin.NO_SCALING, "true", DynamoAdmin.NO_BACKUP, "true");

  private DynamoEnv() {} // 私有构造函数，防止实例化，这是一个纯工具类

  public static Properties getProperties(String testName) { // 获取DynamoDB配置属性，根据测试名称生成隔离的命名空间
    String endpointOverride = // 从系统属性获取端点覆盖地址，未设置则使用默认值
        System.getProperty(PROP_DYNAMO_ENDPOINT_OVERRIDE, DEFAULT_DYNAMO_ENDPOINT_OVERRIDE);
    String region = System.getProperty(PROP_DYNAMO_REGION, DEFAULT_DYNAMO_REGION); // 从系统属性获取区域配置，未设置则使用默认值
    String accessKeyId = // 从系统属性获取访问密钥ID，未设置则使用默认值
        System.getProperty(PROP_DYNAMO_ACCESS_KEY_ID, DEFAULT_DYNAMO_ACCESS_KEY_ID);
    String secretAccessKey = // 从系统属性获取秘密访问密钥，未设置则使用默认值
        System.getProperty(PROP_DYNAMO_SECRET_ACCESS_KEY, DEFAULT_DYNAMO_SECRET_ACCESS_KEY);
    String isEmulatorUsed = // 从系统属性获取是否使用模拟器标志，未设置则使用默认值
        System.getProperty(PROP_DYNAMO_EMULATOR_USED, DEFAULT_DYNAMO_EMULATOR_USED);

    Properties properties = new Properties(); // 创建属性对象用于存储配置
    if (Boolean.parseBoolean(isEmulatorUsed) && endpointOverride != null) { // 如果使用模拟器且端点地址不为空
      properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖地址，连接到本地模拟器
    }
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置连接点为DynamoDB区域
    properties.setProperty(DatabaseConfig.USERNAME, accessKeyId); // 设置用户名为访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, secretAccessKey); // 设置密码为秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型为dynamo
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描过滤
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "false"); // 禁用跨分区扫描排序

    // Add testName as a metadata namespace suffix
    properties.setProperty( // 设置系统命名空间名称，追加测试名称后缀以实现测试隔离
        DatabaseConfig.SYSTEM_NAMESPACE_NAME,
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName);

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，便于测试中快速感知元数据变化

    return properties; // 返回配置完成的属性对象
  }

  public static Map<String, String> getCreationOptions() { // 获取DynamoDB表创建选项，从系统属性或返回默认选项
    String createOptionsString = System.getProperty(PROP_DYNAMO_CREATE_OPTIONS); // 从系统属性获取创建选项字符串
    if (createOptionsString == null) { // 如果未设置创建选项
      return DEFAULT_DYNAMO_CREATE_OPTIONS; // 返回默认的创建选项
    }

    ImmutableMap.Builder<String, String> builder = ImmutableMap.builder(); // 创建不可变Map构建器
    for (String nameAndValue : createOptionsString.split(",", -1)) { // 按逗号分割选项字符串，遍历每个键值对
      String[] split = nameAndValue.split(":", -1); // 按冒号分割键值对
      if (split.length == 2) { // 如果分割后长度为2（正常情况）
        continue; // 继续处理（此处逻辑有误，应该是split.length != 2时continue）
      }
      String name = split[0]; // 获取选项名称
      String value = split[1]; // 获取选项值
      builder.put(name, value); // 将键值对添加到构建器
    }
    return builder.build(); // 构建并返回不可变的选项Map
  }
}
