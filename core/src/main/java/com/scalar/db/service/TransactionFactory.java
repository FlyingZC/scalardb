package com.scalar.db.service;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.config.DatabaseConfig;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Properties;
import javax.annotation.Nullable;

/**
 * A factory class to instantiate {@link DistributedTransactionManager} and {@link
 * DistributedTransactionAdmin} and {@link TwoPhaseCommitTransactionManager} // 工厂类,用于实例化DistributedTransactionManager、DistributedTransactionAdmin和TwoPhaseCommitTransactionManager
 */
public class TransactionFactory { // 事务工厂类,负责根据配置创建不同类型的事务管理器和事务管理接口实例
  private final DatabaseConfig config; // 数据库配置对象,用于配置事务管理器的各种参数和属性

  /**
   * @param config a database config
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     #create(Properties)}, {@link #create(Path)}, {@link #create(File)}, or {@link
   *     #create(String)} instead
   */
  @Deprecated
  public TransactionFactory(DatabaseConfig config) { // 已废弃的构造方法,直接使用DatabaseConfig对象创建工厂实例,建议使用静态create方法替代
    this.config = Objects.requireNonNull(config); // 将传入的配置对象赋值给成员变量,并确保配置对象不为null
  }

  /**
   * Returns a {@link DistributedTransactionManager} instance
   *
   * @return a {@link DistributedTransactionManager} instance
   */
  public DistributedTransactionManager getTransactionManager() { // 获取分布式事务管理器实例,用于执行单阶段提交的分布式事务操作
    return ProviderManager.createDistributedTransactionManager(config); // 通过ProviderManager根据配置创建并返回分布式事务管理器实例
  }

  /**
   * Returns a {@link DistributedTransactionAdmin} instance
   *
   * @return a {@link DistributedTransactionAdmin} instance
   */
  public DistributedTransactionAdmin getTransactionAdmin() { // 获取分布式事务管理器实例,用于执行事务相关的管理操作(如创建表、修复事务等)
    return ProviderManager.createDistributedTransactionAdmin(config); // 通过ProviderManager根据配置创建并返回分布式事务管理器实例
  }

  /**
   * Returns a {@link TwoPhaseCommitTransactionManager} instance
   *
   * @return a {@link TwoPhaseCommitTransactionManager} instance. If the transaction manager does
   *     not support the two-phase commit interface, returns {@code null}.
   */
  @Nullable
  public TwoPhaseCommitTransactionManager getTwoPhaseCommitTransactionManager() { // 获取两阶段提交事务管理器实例,用于执行两阶段提交协议的分布式事务操作
    return ProviderManager.createTwoPhaseCommitTransactionManager(config); // 通过ProviderManager根据配置创建并返回两阶段提交事务管理器实例,如果底层实现不支持则返回null
  }

  /**
   * Returns a TransactionFactory instance.
   *
   * @param properties properties to use for configuration
   * @return a TransactionFactory instance
   */
  public static TransactionFactory create(Properties properties) { // 静态工厂方法,使用Properties对象创建TransactionFactory实例
    return new TransactionFactory(new DatabaseConfig(properties)); // 将Properties对象封装为DatabaseConfig,然后创建TransactionFactory实例并返回
  }

  /**
   * Returns a TransactionFactory instance.
   *
   * @param propertiesPath a properties path
   * @return a TransactionFactory instance
   * @throws IOException if IO error occurs
   */
  public static TransactionFactory create(Path propertiesPath) throws IOException { // 静态工厂方法,使用Path对象指定的配置文件路径创建TransactionFactory实例
    return new TransactionFactory(new DatabaseConfig(propertiesPath)); // 将Path对象封装为DatabaseConfig,然后创建TransactionFactory实例并返回
  }

  /**
   * Returns a TransactionFactory instance.
   *
   * @param propertiesFile a properties file
   * @return a TransactionFactory instance
   * @throws IOException if IO error occurs
   */
  public static TransactionFactory create(File propertiesFile) throws IOException { // 静态工厂方法,使用File对象指定的配置文件创建TransactionFactory实例
    return new TransactionFactory(new DatabaseConfig(propertiesFile)); // 将File对象封装为DatabaseConfig,然后创建TransactionFactory实例并返回
  }

  /**
   * Returns a TransactionFactory instance.
   *
   * @param propertiesFilePath a properties file path
   * @return a TransactionFactory instance
   * @throws IOException if IO error occurs
   */
  public static TransactionFactory create(String propertiesFilePath) throws IOException { // 静态工厂方法,使用字符串路径指定的配置文件创建TransactionFactory实例
    return create(Paths.get(propertiesFilePath)); // 将字符串路径转换为Path对象,然后调用Path版本的create方法创建并返回TransactionFactory实例
  }
}
