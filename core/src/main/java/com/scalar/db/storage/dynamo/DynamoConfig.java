package com.scalar.db.storage.dynamo;

import static com.scalar.db.config.ConfigUtils.getString;

import com.scalar.db.common.CoreError;
import com.scalar.db.config.DatabaseConfig;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Immutable
public class DynamoConfig { // DynamoDB存储的配置类，负责解析和封装DynamoDB连接所需的所有配置参数，包括区域、访问密钥、端点覆盖等核心配置项
  private static final Logger logger = LoggerFactory.getLogger(DynamoConfig.class); // 日志记录器，用于记录配置解析过程中的警告和错误信息

  public static final String STORAGE_NAME = "dynamo"; // 存储类型名称常量，标识使用DynamoDB作为底层存储
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 配置属性前缀，所有DynamoDB相关配置都以此前缀开头，格式为"scalar.db.dynamo."
  public static final String ENDPOINT_OVERRIDE = PREFIX + "endpoint_override"; // 端点覆盖配置键，用于指定自定义的DynamoDB服务端点URL

  /** @deprecated As of 5.0, will be removed. */
  @Deprecated
  public static final String TABLE_METADATA_NAMESPACE = PREFIX + "table_metadata.namespace"; // 表元数据命名空间配置键，已废弃，将在5.0版本移除

  public static final String NAMESPACE_PREFIX = PREFIX + "namespace.prefix"; // 命名空间前缀配置键，用于为所有表名添加统一的前缀

  private final String region; // AWS区域配置，指定DynamoDB服务所在的地理区域，如"us-east-1"
  private final String accessKeyId; // AWS访问密钥ID，用于身份验证和授权访问DynamoDB服务
  private final String secretAccessKey; // AWS秘密访问密钥，与accessKeyId配对使用，用于身份验证
  @Nullable private final String endpointOverride; // 可选的自定义端点URL，用于连接本地DynamoDB或其他兼容服务
  private final String metadataNamespace; // 元数据命名空间，用于存储ScalarDB系统元数据的表所在命名空间
  @Nullable private final String namespacePrefix; // 可选的命名空间前缀，用于在所有表名前添加统一前缀以实现多租户隔离

  public DynamoConfig(DatabaseConfig databaseConfig) { // 构造函数，从DatabaseConfig对象中解析并初始化所有DynamoDB相关配置参数
    String storage = databaseConfig.getStorage(); // 获取配置的存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为dynamo
      throw new IllegalArgumentException( // 如果不是dynamo则抛出异常，确保配置正确
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'");
    }

    if (databaseConfig.getContactPoints().isEmpty()) { // 检查联系点配置是否为空
      throw new IllegalArgumentException(CoreError.INVALID_CONTACT_POINTS.buildMessage()); // 如果为空则抛出异常，因为DynamoDB需要区域配置
    }
    region = databaseConfig.getContactPoints().get(0); // 从联系点列表中获取第一个元素作为AWS区域
    accessKeyId = databaseConfig.getUsername().orElse(null); // 获取用户名作为AWS访问密钥ID，如果不存在则为null
    secretAccessKey = databaseConfig.getPassword().orElse(null); // 获取密码作为AWS秘密访问密钥，如果不存在则为null
    if (databaseConfig.getProperties().containsKey("scalar.db.dynamo.endpoint-override")) { // 检查是否使用了旧版本的端点覆盖配置键
      logger.warn( // 记录警告日志，提示用户使用新配置键
          "The property \"scalar.db.dynamo.endpoint-override\" is deprecated and will be removed in 5.0.0. "
              + "Please use \""
              + ENDPOINT_OVERRIDE
              + "\" instead");
    }
    endpointOverride = // 解析端点覆盖配置，优先使用新配置键，不存在则尝试旧配置键以保持向后兼容
        getString(
            databaseConfig.getProperties(),
            ENDPOINT_OVERRIDE,
            getString(
                databaseConfig.getProperties(),
                "scalar.db.dynamo.endpoint-override", // for backward compatibility
                null));
    if (databaseConfig.getProperties().containsKey(TABLE_METADATA_NAMESPACE)) { // 检查是否使用了已废弃的表元数据命名空间配置键
      logger.warn( // 记录警告日志，提示该配置键将在5.0版本移除
          "The configuration property \""
              + TABLE_METADATA_NAMESPACE
              + "\" is deprecated and will be removed in 5.0.0.");

      metadataNamespace = // 从废弃配置键中获取元数据命名空间，如果不存在则使用默认系统命名空间
          getString(
              databaseConfig.getProperties(),
              TABLE_METADATA_NAMESPACE,
              DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME);
    } else {
      metadataNamespace = databaseConfig.getSystemNamespaceName(); // 使用DatabaseConfig中的系统命名空间作为元数据命名空间
    }

    namespacePrefix = getString(databaseConfig.getProperties(), NAMESPACE_PREFIX, null); // 解析命名空间前缀配置，如果不存在则为null
  }

  public String getRegion() { // 获取AWS区域配置
    return region; // 返回配置的AWS区域字符串
  }

  public String getAccessKeyId() { // 获取AWS访问密钥ID
    return accessKeyId; // 返回配置的访问密钥ID字符串
  }

  public String getSecretAccessKey() { // 获取AWS秘密访问密钥
    return secretAccessKey; // 返回配置的秘密访问密钥字符串
  }

  public Optional<String> getEndpointOverride() { // 获取可选的自定义端点URL
    return Optional.ofNullable(endpointOverride); // 将可能为null的端点URL包装为Optional返回
  }

  public String getMetadataNamespace() { // 获取元数据命名空间
    return metadataNamespace; // 返回用于存储系统元数据的命名空间名称
  }

  public Optional<String> getNamespacePrefix() { // 获取可选的命名空间前缀
    return Optional.ofNullable(namespacePrefix); // 将可能为null的命名空间前缀包装为Optional返回
  }
}
