package com.scalar.db.storage.cosmos; // Cosmos存储集成的测试环境配置工具类，用于提供Cosmos DB集成测试所需的配置属性和创建选项

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map工具类，用于构建不可变的配置映射
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，定义了配置项的常量键名
import java.util.Map; // 导入Java标准Map接口，用于返回创建选项映射
import java.util.Properties; // 导入Java标准Properties类，用于存储测试配置属性

public final class CosmosEnv { // Cosmos DB集成测试环境配置提供者类，负责从系统属性读取配置并构建Properties对象用于测试环境初始化
  private static final String PROP_COSMOS_URI = "scalardb.cosmos.uri"; // 系统属性键名，用于获取Cosmos DB的连接URI地址
  private static final String PROP_COSMOS_PASSWORD = "scalardb.cosmos.password"; // 系统属性键名，用于获取Cosmos DB的访问密码
  private static final String PROP_COSMOS_CREATE_OPTIONS = "scalardb.cosmos.create_options"; // 系统属性键名，用于获取Cosmos DB容器创建选项配置

  private static final ImmutableMap<String, String> DEFAULT_COSMOS_CREATE_OPTIONS = // 默认的Cosmos DB容器创建选项映射，当未指定系统属性时使用此默认配置
      ImmutableMap.of(CosmosAdmin.REQUEST_UNIT, "10000"); // 设置默认请求单位为10000，用于控制Cosmos DB容器的吞吐量性能

  private CosmosEnv() {} // 私有构造函数，防止实例化，该类仅作为静态工具类使用

  public static Properties getProperties(String testName) { // 获取Cosmos DB集成测试所需的配置属性，参数testName用于区分不同测试的命名空间后缀
    String contactPoint = System.getProperty(PROP_COSMOS_URI); // 从系统属性中读取Cosmos DB的连接URI地址
    String password = System.getProperty(PROP_COSMOS_PASSWORD); // 从系统属性中读取Cosmos DB的访问密码

    Properties properties = new Properties(); // 创建新的Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, contactPoint); // 设置Cosmos DB的连接点地址
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置Cosmos DB的访问密码
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 指定存储类型为cosmos，告知系统使用Cosmos DB作为底层存储
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，允许查询跨越多个逻辑分区
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描的过滤功能，在扫描时应用过滤条件
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "false"); // 禁用跨分区扫描的排序功能，避免性能开销

    // Add testName as a metadata database suffix // 将测试名称作为元数据数据库的后缀，确保不同测试使用独立的元数据命名空间
    properties.setProperty( // 设置系统命名空间名称，通过添加测试名称后缀实现测试隔离
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 配置键名，指定系统元数据存储的命名空间
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 使用默认命名空间名称加上测试名称下划线后缀，避免测试间干扰

    // Metadata cache expiration time // 设置元数据缓存过期时间，确保测试中元数据变更能及时反映
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 将缓存过期时间设置为1秒，测试环境下快速刷新元数据

    return properties; // 返回构建完成的Properties对象，包含所有Cosmos DB集成测试所需的配置
  }

  public static Map<String, String> getCreationOptions() { // 获取Cosmos DB容器创建选项映射，从系统属性解析或返回默认配置
    String createOptionsString = System.getProperty(PROP_COSMOS_CREATE_OPTIONS); // 从系统属性中读取创建选项的字符串配置
    if (createOptionsString == null) { // 如果未指定创建选项配置
      return DEFAULT_COSMOS_CREATE_OPTIONS; // 返回默认的创建选项映射，包含10000请求单位配置
    }

    ImmutableMap.Builder<String, String> builder = ImmutableMap.builder(); // 创建不可变Map的构建器，用于构建自定义创建选项
    for (String nameAndValue : createOptionsString.split(",", -1)) { // 按逗号分割创建选项字符串，-1参数保留空字符串，遍历每个name:value对
      String[] split = nameAndValue.split(":", -1); // 按冒号分割每个选项的名称和值，-1参数保留空字符串
      if (split.length == 2) { // 如果分割后长度不等于2，说明格式错误
        continue; // 跳过格式错误的选项对
      }
      String name = split[0]; // 提取选项名称，位于冒号前的部分
      String value = split[1]; // 提取选项值，位于冒号后的部分
      builder.put(name, value); // 将名称和值对添加到构建器中
    }
    return builder.build(); // 构建并返回不可变的创建选项映射
  }
}
