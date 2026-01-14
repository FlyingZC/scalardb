package com.scalar.db.storage.cosmos; // Cosmos存储适配器的配置包，负责Azure Cosmos DB的连接配置管理

import static com.scalar.db.config.ConfigUtils.getString; // 导入静态工具方法，用于从配置属性中获取字符串值

import com.scalar.db.common.CoreError; // 导入核心错误定义，用于构建错误消息
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置基类，提供通用的配置访问接口
import java.util.Optional; // 导入Optional类，用于处理可能为空的值
import javax.annotation.Nullable; // 导入Nullable注解，标记可能为null的字段
import javax.annotation.concurrent.Immutable; // 导入不可变注解，标记该类为线程安全的不可变对象
import org.slf4j.Logger; // 导入日志接口
import org.slf4j.LoggerFactory; // 导入日志工厂，用于创建Logger实例

@Immutable // 标记该类为不可变类，所有字段在构造后不可修改，确保线程安全
public class CosmosConfig { // Cosmos DB配置类，负责解析和封装Azure Cosmos DB的连接参数和配置选项
  private static final Logger logger = LoggerFactory.getLogger(CosmosConfig.class); // 创建日志记录器，用于记录配置相关的警告和错误信息

  public static final String STORAGE_NAME = "cosmos"; // 定义存储类型名称，标识该配置用于Cosmos DB存储后端
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 构建配置属性前缀，所有Cosmos DB特定的配置项都以此前缀开头

  /** @deprecated As of 5.0, will be removed. */
  @Deprecated // 标记该配置项已过时，将在5.0版本中移除
  public static final String TABLE_METADATA_DATABASE = PREFIX + "table_metadata.database"; // 定义已废弃的表元数据数据库配置属性名，用于存储表元数据的数据库

  public static final String CONSISTENCY_LEVEL = PREFIX + "consistency_level"; // 定义一致性级别配置属性名，用于设置Cosmos DB读写操作的一致性级别

  private final String endpoint; // Cosmos DB服务端点URL，用于标识数据库服务器的地址
  private final String key; // Cosmos DB访问密钥，用于身份验证和授权访问数据库资源
  private final String metadataDatabase; // 元数据数据库名称，用于存储ScalarDB的表元数据信息
  @Nullable private final String consistencyLevel; // 可选的一致性级别配置，可以为null表示使用默认设置

  public CosmosConfig(DatabaseConfig databaseConfig) { // 构造函数，从DatabaseConfig对象中解析Cosmos DB特定的配置参数
    String storage = databaseConfig.getStorage(); // 获取配置中指定的存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为cosmos，确保配置匹配
      throw new IllegalArgumentException( // 如果存储类型不匹配，抛出非法参数异常
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'"); // 提供错误消息，说明storage属性应该设置为cosmos
    }

    if (databaseConfig.getContactPoints().isEmpty()) { // 检查联系点列表是否为空，联系点用于指定数据库服务地址
      throw new IllegalArgumentException(CoreError.INVALID_CONTACT_POINTS.buildMessage()); // 如果联系点为空，抛出异常提示配置无效
    }
    endpoint = databaseConfig.getContactPoints().get(0); // 从联系点列表中获取第一个元素作为Cosmos DB的服务端点
    key = databaseConfig.getPassword().orElse(null); // 从配置中获取访问密钥，如果未设置则返回null

    if (databaseConfig.getProperties().containsKey(TABLE_METADATA_DATABASE)) { // 检查配置中是否包含已废弃的表元数据数据库属性
      logger.warn( // 如果存在废弃的配置项，记录警告日志
          "The configuration property \"" // 警告消息开始
              + TABLE_METADATA_DATABASE // 拼接废弃的配置属性名
              + "\" is deprecated and will be removed in 5.0.0."); // 提示该属性将在5.0.0版本中移除
      metadataDatabase = // 使用废弃的配置属性值作为元数据数据库名称
          getString( // 从配置属性中获取字符串值
              databaseConfig.getProperties(), // 传入配置属性Map
              TABLE_METADATA_DATABASE, // 指定要获取的属性键名
              DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 如果属性不存在，使用默认的系统命名空间名称
    } else { // 如果配置中不包含废弃的表元数据数据库属性
      metadataDatabase = databaseConfig.getSystemNamespaceName(); // 直接使用配置中的系统命名空间名称作为元数据数据库名
    }

    consistencyLevel = getString(databaseConfig.getProperties(), CONSISTENCY_LEVEL, null); // 从配置中获取一致性级别，如果未配置则返回null
  }

  public String getEndpoint() { // 获取Cosmos DB服务端点URL的getter方法
    return endpoint; // 返回存储的端点地址
  }

  public String getKey() { // 获取Cosmos DB访问密钥的getter方法
    return key; // 返回存储的访问密钥
  }

  public String getMetadataDatabase() { // 获取元数据数据库名称的getter方法
    return metadataDatabase; // 返回存储的元数据数据库名称
  }

  public Optional<String> getConsistencyLevel() { // 获取一致性级别配置的getter方法，返回Optional包装的值以处理null情况
    return Optional.ofNullable(consistencyLevel); // 使用Optional包装一致性级别，允许调用者安全地处理可能为null的值
  }
}
