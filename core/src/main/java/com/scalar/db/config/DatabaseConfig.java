package com.scalar.db.config;

import static com.google.common.base.Preconditions.checkArgument;
import static com.scalar.db.config.ConfigUtils.getBoolean;
import static com.scalar.db.config.ConfigUtils.getInt;
import static com.scalar.db.config.ConfigUtils.getLong;
import static com.scalar.db.config.ConfigUtils.getString;
import static com.scalar.db.config.ConfigUtils.getStringArray;

import com.google.common.collect.ImmutableList;
import com.scalar.db.common.CoreError;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@SuppressFBWarnings("JCIP_FIELD_ISNT_FINAL_IN_IMMUTABLE_CLASS") // 忽略FindBugs警告：虽然类标记为不可变，但某些字段不是final（因为load()方法需要延迟初始化）
@Immutable // 标记此类为不可变类，表示一旦创建就不应该被修改（虽然为了延迟加载使用了非final字段）
public class DatabaseConfig { // ScalarDB数据库配置类，负责从属性文件中加载、解析和管理所有数据库连接和运行时配置参数，是整个ScalarDB框架的配置入口点
  private final Properties props; // 原始属性对象，存储从配置文件加载的所有键值对，作为配置数据的唯一来源
  private ImmutableList<String> contactPoints; // 数据库服务器地址列表，支持多个节点以实现高可用，如Cassandra集群的节点地址
  private int contactPort; // 数据库服务器端口号，用于连接数据库服务的网络端口，默认为0表示使用各存储实现的默认端口
  @Nullable private String username; // 数据库认证用户名，可为空，用于连接需要认证的数据库服务
  @Nullable private String password; // 数据库认证密码，可为空，与username配合使用完成身份验证
  private String storage; // 存储后端类型，指定使用哪种底层存储实现，如cassandra、dynamo、jdbc、cosmos、multistorage、objectstorage等
  private String transactionManager; // 事务管理器类型，指定使用哪种事务管理实现，如consensus-commit、two-phase-consensus-commit等
  private long metadataCacheExpirationTimeSecs; // 元数据缓存过期时间（秒），控制表结构等元数据在内存中的缓存时长，减少频繁查询系统表的开销
  private long activeTransactionManagementExpirationTimeMillis; // 活跃事务管理过期时间（毫秒），用于事务超时检测和清理，防止悬挂事务占用资源
  @Nullable private String defaultNamespaceName; // 默认命名空间名称，可为空，当操作未指定命名空间时使用的默认值
  private boolean crossPartitionScanEnabled; // 是否启用跨分区扫描，允许扫描跨越多个分区的数据，默认关闭以避免性能问题
  private boolean crossPartitionScanFilteringEnabled; // 是否启用跨分区扫描过滤，在跨分区扫描时在服务端进行过滤，减少网络传输数据量
  private boolean crossPartitionScanOrderingEnabled; // 是否启用跨分区扫描排序，在跨分区扫描时对结果进行排序，保证结果有序
  private String systemNamespaceName; // 系统命名空间名称，用于存储ScalarDB内部元数据（如事务状态、协调器信息等）的专用命名空间
  private int scanFetchSize; // 扫描操作的每次获取大小，控制每次从数据库获取的记录数量，平衡内存使用和网络往返次数

  public static final String PREFIX = "scalar.db."; // 配置项前缀，所有ScalarDB配置项都以该前缀开头，便于区分其他配置
  public static final String CONTACT_POINTS = PREFIX + "contact_points"; // 数据库服务器地址配置项名称
  public static final String CONTACT_PORT = PREFIX + "contact_port"; // 数据库服务器端口配置项名称
  public static final String USERNAME = PREFIX + "username"; // 数据库用户名配置项名称
  public static final String PASSWORD = PREFIX + "password"; // 数据库密码配置项名称
  public static final String STORAGE = PREFIX + "storage"; // 存储后端类型配置项名称
  public static final String TRANSACTION_MANAGER = PREFIX + "transaction_manager"; // 事务管理器类型配置项名称
  public static final String METADATA_CACHE_EXPIRATION_TIME_SECS = // 元数据缓存过期时间配置项名称
      PREFIX + "metadata.cache_expiration_time_secs";
  public static final String ACTIVE_TRANSACTION_MANAGEMENT_EXPIRATION_TIME_MILLIS = // 活跃事务管理过期时间配置项名称
      PREFIX + "active_transaction_management.expiration_time_millis";
  public static final String DEFAULT_NAMESPACE_NAME = PREFIX + "default_namespace_name"; // 默认命名空间配置项名称
  public static final String SCAN_PREFIX = PREFIX + "cross_partition_scan."; // 跨分区扫描配置项前缀
  public static final String CROSS_PARTITION_SCAN = SCAN_PREFIX + "enabled"; // 跨分区扫描开关配置项名称
  public static final String CROSS_PARTITION_SCAN_FILTERING = SCAN_PREFIX + "filtering.enabled"; // 跨分区扫描过滤开关配置项名称
  public static final String CROSS_PARTITION_SCAN_ORDERING = SCAN_PREFIX + "ordering.enabled"; // 跨分区扫描排序开关配置项名称
  public static final String SYSTEM_NAMESPACE_NAME = PREFIX + "system_namespace_name"; // 系统命名空间配置项名称
  public static final String SCAN_FETCH_SIZE = PREFIX + "scan_fetch_size"; // 扫描获取大小配置项名称

  public static final int DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS = 60; // 默认元数据缓存过期时间（60秒）
  public static final String DEFAULT_SYSTEM_NAMESPACE_NAME = "scalardb"; // 默认系统命名空间名称
  public static final int DEFAULT_SCAN_FETCH_SIZE = 10; // 默认扫描获取大小（每次获取10条记录）

  public DatabaseConfig(File propertiesFile) throws IOException { // 构造函数：从文件对象加载配置，适用于从本地文件系统读取配置的场景
    try (FileInputStream stream = new FileInputStream(propertiesFile)) { // 创建文件输入流，使用try-with-resources确保流自动关闭
      props = new Properties(); // 创建新的Properties对象用于存储配置
      props.load(stream); // 从输入流加载属性键值对到props对象
    } // 自动关闭FileInputStream流
    load(); // 调用load方法解析和验证配置参数
  }

  public DatabaseConfig(InputStream stream) throws IOException { // 构造函数：从输入流加载配置，适用于从任意来源（如类路径、网络等）读取配置的场景
    props = new Properties(); // 创建新的Properties对象用于存储配置
    props.load(stream); // 从输入流加载属性键值对到props对象
    load(); // 调用load方法解析和验证配置参数
  }

  public DatabaseConfig(Properties properties) { // 构造函数：从Properties对象直接加载配置，适用于程序化构建配置的场景
    props = new Properties(); // 创建新的Properties对象用于存储配置
    props.putAll(properties); // 将传入的Properties对象的所有键值对复制到props对象
    load(); // 调用load方法解析和验证配置参数
  }

  public DatabaseConfig(Path propertiesPath) throws IOException { // 构造函数：从Path对象加载配置，提供更灵活的文件路径处理方式
    this(propertiesPath.toFile()); // 转换为File对象后调用File构造函数，复用文件加载逻辑
  }

  public Properties getProperties() { // 获取配置属性对象的副本方法，防止外部直接修改内部状态，保证不可变性
    Properties ret = new Properties(); // 创建新的Properties对象作为返回值
    ret.putAll(props); // 将内部props的所有键值对复制到返回对象
    return ret; // 返回配置的副本，保护内部数据不被外部修改
  }

  protected void load() { // 核心配置加载方法：从props对象中提取、验证并设置所有配置参数，是配置初始化的入口点
    storage = getString(getProperties(), STORAGE, "cassandra"); // 获取存储类型配置，默认值为cassandra
    contactPoints = // 获取数据库服务器地址列表配置，默认为空数组
        ImmutableList.copyOf(getStringArray(getProperties(), CONTACT_POINTS, new String[0])); // 使用ImmutableList封装确保不可变性
    contactPort = getInt(getProperties(), CONTACT_PORT, 0); // 获取数据库端口配置，默认为0表示使用存储实现的默认端口
    checkArgument(contactPort >= 0, CoreError.INVALID_CONTACT_PORT.buildMessage()); // 验证端口值必须非负，否则抛出IllegalArgumentException
    username = getString(getProperties(), USERNAME, null); // 获取用户名配置，默认为null表示不需要认证
    password = getString(getProperties(), PASSWORD, null); // 获取密码配置，默认为null表示不需要认证
    transactionManager = getTransactionManager(getProperties()); // 获取事务管理器类型配置
    metadataCacheExpirationTimeSecs = getMetadataCacheExpirationTimeSecs(getProperties()); // 获取元数据缓存过期时间配置
    activeTransactionManagementExpirationTimeMillis = // 获取活跃事务管理过期时间配置
        getActiveTransactionManagementExpirationTimeMillis(getProperties()); // 用于事务超时和清理
    defaultNamespaceName = getString(getProperties(), DEFAULT_NAMESPACE_NAME, null); // 获取默认命名空间配置，默认为null
    crossPartitionScanEnabled = getBoolean(getProperties(), CROSS_PARTITION_SCAN, false); // 获取跨分区扫描开关配置，默认关闭
    crossPartitionScanFilteringEnabled = // 获取跨分区扫描过滤开关配置，默认关闭
        getBoolean(getProperties(), CROSS_PARTITION_SCAN_FILTERING, false); // 需要crossPartitionScanEnabled为true才能生效
    crossPartitionScanOrderingEnabled = // 获取跨分区扫描排序开关配置，默认关闭
        getBoolean(getProperties(), CROSS_PARTITION_SCAN_ORDERING, false); // 需要crossPartitionScanEnabled为true才能生效

    if (!crossPartitionScanEnabled // 验证配置逻辑：如果跨分区扫描未启用
        && (crossPartitionScanFilteringEnabled || crossPartitionScanOrderingEnabled)) { // 但启用了过滤或排序功能
      throw new IllegalArgumentException( // 抛出IllegalArgumentException，提示配置错误
          CoreError // 使用CoreError定义的错误消息
              .CROSS_PARTITION_SCAN_MUST_BE_ENABLED_TO_USE_CROSS_PARTITION_SCAN_WITH_FILTERING_OR_ORDERING // 错误类型：必须先启用跨分区扫描才能使用过滤或排序
              .buildMessage()); // 构建完整的错误消息
    } // 结束配置验证逻辑

    systemNamespaceName = getSystemNamespaceName(getProperties()); // 获取系统命名空间配置，用于存储内部元数据

    scanFetchSize = getInt(getProperties(), SCAN_FETCH_SIZE, DEFAULT_SCAN_FETCH_SIZE); // 获取扫描获取大小配置，使用默认值10
  }

  public List<String> getContactPoints() { // 获取数据库服务器地址列表的getter方法
    return contactPoints; // 返回不可变的联系人地址列表
  }

  public int getContactPort() { // 获取数据库服务器端口号的getter方法
    return contactPort; // 返回端口号
  }

  public Optional<String> getUsername() { // 获取用户名的getter方法，使用Optional包装以处理可能为null的情况
    return Optional.ofNullable(username); // 返回Optional包装的用户名，支持空值安全访问
  }

  public Optional<String> getPassword() { // 获取密码的getter方法，使用Optional包装以处理可能为null的情况
    return Optional.ofNullable(password); // 返回Optional包装的密码，支持空值安全访问
  }

  public String getStorage() { // 获取存储后端类型的getter方法
    return storage; // 返回存储类型字符串，如cassandra、dynamo等
  }

  public String getTransactionManager() { // 获取事务管理器类型的getter方法
    return transactionManager; // 返回事务管理器类型字符串，如consensus-commit等
  }

  public long getMetadataCacheExpirationTimeSecs() { // 获取元数据缓存过期时间的getter方法
    return metadataCacheExpirationTimeSecs; // 返回缓存过期时间（秒）
  }

  public long getActiveTransactionManagementExpirationTimeMillis() { // 获取活跃事务管理过期时间的getter方法
    return activeTransactionManagementExpirationTimeMillis; // 返回事务管理过期时间（毫秒）
  }

  public Optional<String> getDefaultNamespaceName() { // 获取默认命名空间名称的getter方法，使用Optional包装
    return Optional.ofNullable(defaultNamespaceName); // 返回Optional包装的默认命名空间名称，支持空值
  }

  public boolean isCrossPartitionScanEnabled() { // 判断是否启用跨分区扫描的getter方法
    return crossPartitionScanEnabled; // 返回跨分区扫描开关状态
  }

  public boolean isCrossPartitionScanFilteringEnabled() { // 判断是否启用跨分区扫描过滤的getter方法
    return crossPartitionScanFilteringEnabled; // 返回跨分区扫描过滤开关状态
  }

  public boolean isCrossPartitionScanOrderingEnabled() { // 判断是否启用跨分区扫描排序的getter方法
    return crossPartitionScanOrderingEnabled; // 返回跨分区扫描排序开关状态
  }

  public String getSystemNamespaceName() { // 获取系统命名空间名称的getter方法
    return systemNamespaceName; // 返回系统命名空间名称，用于存储内部元数据
  }

  public int getScanFetchSize() { // 获取扫描获取大小的getter方法
    return scanFetchSize; // 返回每次扫描获取的记录数量
  }

  public static String getTransactionManager(Properties properties) { // 静态方法：从Properties对象获取事务管理器类型，默认为consensus-commit
    return getString(properties, TRANSACTION_MANAGER, "consensus-commit"); // 返回事务管理器配置值，默认使用consensus-commit实现
  }

  public static long getMetadataCacheExpirationTimeSecs(Properties properties) { // 静态方法：从Properties对象获取元数据缓存过期时间
    return getLong( // 调用getLong方法获取长整型配置值
        properties, // 传入属性对象
        METADATA_CACHE_EXPIRATION_TIME_SECS, // 配置项名称
        DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS); // 默认值为60秒
  }

  public static long getActiveTransactionManagementExpirationTimeMillis(Properties properties) { // 静态方法：从Properties对象获取活跃事务管理过期时间
    return getLong(properties, ACTIVE_TRANSACTION_MANAGEMENT_EXPIRATION_TIME_MILLIS, -1); // 返回配置值，默认为-1表示不限制
  }

  public static String getSystemNamespaceName(Properties properties) { // 静态方法：从Properties对象获取系统命名空间名称
    return getString(properties, SYSTEM_NAMESPACE_NAME, DEFAULT_SYSTEM_NAMESPACE_NAME); // 返回配置值，默认为scalardb
  }
}