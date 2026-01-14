package com.scalar.db.service;

import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.config.DatabaseConfig;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Properties;

/** A factory class to instantiate {@link DistributedStorage} and {@link DistributedStorageAdmin} */ // 工厂类，用于创建 DistributedStorage 和 DistributedStorageAdmin 实例，是 Scalardb 框架中服务层与存储层之间的桥梁，负责根据配置初始化存储服务
public class StorageFactory { // 存储工厂类，采用工厂模式封装存储实例的创建逻辑，隐藏了底层存储实现（如 Cassandra、DynamoDB、JDBC 等）的复杂性
  private final DatabaseConfig config; // 数据库配置对象，包含连接信息、存储类型、性能参数等核心配置，用于指导存储实例的创建和初始化

  /**
   * @param config a database config
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     #create(Properties)}, {@link #create(Path)}, {@link #create(File)}, or {@link
   *     #create(String)} instead
   */
  @Deprecated
  public StorageFactory(DatabaseConfig config) { // 已废弃的构造函数，直接接收 DatabaseConfig 对象，建议使用静态 create 方法替代以提供更灵活的配置加载方式
    this.config = Objects.requireNonNull(config); // 使用 Objects.requireNonNull 确保配置对象不为空，空值会立即抛出 NullPointerException，遵循快速失败原则
  }

  /**
   * Returns a {@link DistributedStorage} instance
   *
   * @return a {@link DistributedStorage} instance
   */
  public DistributedStorage getStorage() { // 获取分布式存储实例的方法，根据配置创建具体的存储实现（如 CassandraStorage、DynamoDBStorage 等）
    return ProviderManager.createDistributedStorage(config); // 委托给 ProviderManager 创建存储实例，ProviderManager 负责根据配置中的存储类型选择对应的提供者并实例化
  }

  /**
   * Returns a {@link DistributedStorageAdmin} instance
   *
   * @return a {@link DistributedStorageAdmin} instance
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     #getStorageAdmin()} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public DistributedStorageAdmin getAdmin() { // 已废弃的管理员实例获取方法，仅作为 getStorageAdmin 的别名，保持向后兼容性
    return getStorageAdmin(); // 直接调用新的 getStorageAdmin 方法，实现逻辑复用
  }

  /**
   * Returns a {@link DistributedStorageAdmin} instance
   *
   * @return a {@link DistributedStorageAdmin} instance
   */
  public DistributedStorageAdmin getStorageAdmin() { // 获取分布式存储管理员实例的方法，用于执行表管理、索引创建、数据迁移等管理操作
    return ProviderManager.createDistributedStorageAdmin(config); // 委托给 ProviderManager 创建管理员实例，ProviderManager 根据配置选择对应的管理员实现
  }

  /**
   * Returns a StorageFactory instance.
   *
   * @param properties properties to use for configuration
   * @return a StorageFactory instance
   */
  public static StorageFactory create(Properties properties) { // 静态工厂方法，接收 Properties 对象创建 StorageFactory 实例，支持从内存中的配置属性初始化
    return new StorageFactory(new DatabaseConfig(properties)); // 将 Properties 封装为 DatabaseConfig 后创建 StorageFactory，实现配置与工厂的解耦
  }

  /**
   * Returns a StorageFactory instance.
   *
   * @param propertiesPath a properties path
   * @return a StorageFactory instance
   * @throws IOException if IO error occurs
   */
  public static StorageFactory create(Path propertiesPath) throws IOException { // 静态工厂方法，接收 Path 对象创建 StorageFactory 实例，支持从文件系统路径加载配置文件
    return new StorageFactory(new DatabaseConfig(propertiesPath)); // 将 Path 封装为 DatabaseConfig 后创建 StorageFactory，DatabaseConfig 会读取路径指向的配置文件
  }

  /**
   * Returns a StorageFactory instance.
   *
   * @param propertiesFile a properties file
   * @return a StorageFactory instance
   * @throws IOException if IO error occurs
   */
  public static StorageFactory create(File propertiesFile) throws IOException { // 静态工厂方法，接收 File 对象创建 StorageFactory 实例，提供面向文件的配置加载方式
    return new StorageFactory(new DatabaseConfig(propertiesFile)); // 将 File 封装为 DatabaseConfig 后创建 StorageFactory，DatabaseConfig 会读取文件内容
  }

  /**
   * Returns a StorageFactory instance.
   *
   * @param propertiesFilePath a properties file path
   * @return a StorageFactory instance
   * @throws IOException if IO error occurs
   */
  public static StorageFactory create(String propertiesFilePath) throws IOException { // 静态工厂方法，接收字符串路径创建 StorageFactory 实例，最便捷的配置加载方式，直接传入文件路径字符串
    return create(Paths.get(propertiesFilePath)); // 将字符串路径转换为 Path 对象后调用 Path 版本的 create 方法，实现方法重载的逻辑复用
  }
}
