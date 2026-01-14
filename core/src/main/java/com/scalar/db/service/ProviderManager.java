package com.scalar.db.service;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedStorageProvider;
import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.DistributedTransactionProvider;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.common.CoreError;
import com.scalar.db.config.DatabaseConfig;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import javax.annotation.Nullable;

/**
 * This class loads {@link DistributedStorageProvider} and {@link DistributedTransactionProvider}
 * instances with {@link ServiceLoader} and cache them.
 */
final class ProviderManager { // 提供者管理器类：负责使用Java SPI机制加载并缓存分布式存储提供者和分布式事务提供者实例，是scalardb框架中服务发现和实例化的核心工厂类

  // cache for DistributedStorageProvider instances
  private static final Map<String, DistributedStorageProvider> DISTRIBUTED_STORAGE_PROVIDERS; // 分布式存储提供者缓存：使用不可变Map存储已加载的存储提供者实例，键为提供者名称的小写形式，值为提供者实例，确保线程安全和快速查找

  // cache for DistributedTransactionProvider instances
  private static final Map<String, DistributedTransactionProvider>
      DISTRIBUTED_TRANSACTION_PROVIDERS; // 分布式事务提供者缓存：使用不可变Map存储已加载的事务提供者实例，键为提供者名称的小写形式，值为提供者实例，确保线程安全和快速查找

  private ProviderManager() {} // 私有构造函数：防止实例化，该类仅作为工具类使用所有方法都是静态的

  static { // 静态初始化块：在类加载时执行，通过ServiceLoader机制自动发现并加载所有实现了DistributedStorageProvider和DistributedTransactionProvider接口的SPI实现类
    // load DistributedStorageProvider with ServiceLoader
    ImmutableMap.Builder<String, DistributedStorageProvider> distributedStorageProvidersBuilder =
        ImmutableMap.builder(); // 创建不可变Map构建器：用于构建存储提供者缓存，确保构建完成后Map不可变从而保证线程安全
    ServiceLoader<DistributedStorageProvider> distributedStorageProviderServiceLoader =
        ServiceLoader.load(DistributedStorageProvider.class); // 使用ServiceLoader加载所有DistributedStorageProvider接口的实现类：通过Java SPI机制从classpath的META-INF/services目录下读取配置文件
    for (DistributedStorageProvider distributedStorageProvider :
        distributedStorageProviderServiceLoader) { // 遍历所有加载到的存储提供者实例：ServiceLoader会延迟加载实现类，这里会触发所有提供者的实例化
      distributedStorageProvidersBuilder.put(
          distributedStorageProvider.getName().toLowerCase(Locale.ROOT),
          distributedStorageProvider); // 将提供者实例存入缓存：使用提供者名称的小写形式作为键，确保查找时不区分大小写，Locale.ROOT保证跨平台一致性
    }
    DISTRIBUTED_STORAGE_PROVIDERS = distributedStorageProvidersBuilder.build(); // 构建不可变的存储提供者缓存：将构建器转换为不可变Map并赋值给静态字段，此后缓存内容不可修改

    // load DistributedTransactionProvider with ServiceLoader
    ImmutableMap.Builder<String, DistributedTransactionProvider>
        distributedTransactionProvidersBuilder = ImmutableMap.builder(); // 创建不可变Map构建器：用于构建事务提供者缓存，确保构建完成后Map不可变从而保证线程安全
    ServiceLoader<DistributedTransactionProvider> distributedTransactionProviderServiceLoader =
        ServiceLoader.load(DistributedTransactionProvider.class); // 使用ServiceLoader加载所有DistributedTransactionProvider接口的实现类：通过Java SPI机制从classpath的META-INF/services目录下读取配置文件
    for (DistributedTransactionProvider distributedTransactionProvider :
        distributedTransactionProviderServiceLoader) { // 遍历所有加载到的事务提供者实例：ServiceLoader会延迟加载实现类，这里会触发所有提供者的实例化
      distributedTransactionProvidersBuilder.put(
          distributedTransactionProvider.getName().toLowerCase(Locale.ROOT),
          distributedTransactionProvider); // 将提供者实例存入缓存：使用提供者名称的小写形式作为键，确保查找时不区分大小写，Locale.ROOT保证跨平台一致性
    }
    DISTRIBUTED_TRANSACTION_PROVIDERS = distributedTransactionProvidersBuilder.build(); // 构建不可变的事务提供者缓存：将构建器转换为不可变Map并赋值给静态字段，此后缓存内容不可修改
  }

  /**
   * Returns an instance of {@link DistributedStorage}.
   *
   * @param config a database config
   * @return an instance of {@link DistributedStorage}
   */
  public static DistributedStorage createDistributedStorage(DatabaseConfig config) { // 创建分布式存储实例：根据配置文件中的存储类型名称从缓存中获取对应的提供者，并委托提供者创建具体的存储实现
    return getDistributedStorageProvider(config.getStorage()).createDistributedStorage(config); // 获取存储提供者并创建存储实例：先从配置中读取存储类型名称，然后从缓存中查找对应的提供者实例，最后调用提供者的创建方法返回具体的DistributedStorage实现
  }

  /**
   * Returns an instance of {@link DistributedStorageAdmin}.
   *
   * @param config a database config
   * @return an instance of {@link DistributedStorageAdmin}
   */
  public static DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 创建分布式存储管理实例：根据配置文件中的存储类型名称从缓存中获取对应的提供者，并委托提供者创建具体的存储管理实现
    return getDistributedStorageProvider(config.getStorage()).createDistributedStorageAdmin(config); // 获取存储提供者并创建存储管理实例：先从配置中读取存储类型名称，然后从缓存中查找对应的提供者实例，最后调用提供者的创建方法返回具体的DistributedStorageAdmin实现
  }

  private static DistributedStorageProvider getDistributedStorageProvider(String name) { // 获取分布式存储提供者：根据提供者名称从缓存中查找对应的存储提供者实例，内部辅助方法
    String lowerCaseName = name.toLowerCase(Locale.ROOT); // 将提供者名称转换为小写：确保查找时不区分大小写，Locale.ROOT保证跨平台一致性
    if (!DISTRIBUTED_STORAGE_PROVIDERS.containsKey(lowerCaseName)) { // 检查缓存中是否存在该提供者：如果不存在则抛出异常，防止使用不支持的存储类型
      throw new IllegalArgumentException(CoreError.STORAGE_NOT_FOUND.buildMessage(name)); // 抛出非法参数异常：使用CoreError枚举构建错误消息，告知用户指定的存储类型不存在
    }
    return DISTRIBUTED_STORAGE_PROVIDERS.get(lowerCaseName); // 返回对应的存储提供者实例：从缓存中获取并返回已加载的提供者实例
  }

  /**
   * Returns an instance of {@link DistributedTransactionManager}.
   *
   * @param config a database config
   * @return an instance of {@link DistributedTransactionManager}
   */
  public static DistributedTransactionManager createDistributedTransactionManager(
      DatabaseConfig config) { // 创建分布式事务管理器实例：根据配置文件中的事务管理器类型名称从缓存中获取对应的提供者，并委托提供者创建具体的事务管理器实现
    return getDistributedTransactionProvider(config.getTransactionManager())
        .createDistributedTransactionManager(config); // 获取事务提供者并创建事务管理器实例：先从配置中读取事务管理器类型名称，然后从缓存中查找对应的提供者实例，最后调用提供者的创建方法返回具体的DistributedTransactionManager实现
  }

  /**
   * Returns an instance of {@link DistributedTransactionAdmin}.
   *
   * @param config a database config
   * @return an instance of {@link DistributedTransactionAdmin}
   */
  public static DistributedTransactionAdmin createDistributedTransactionAdmin(
      DatabaseConfig config) { // 创建分布式事务管理实例：根据配置文件中的事务管理器类型名称从缓存中获取对应的提供者，并委托提供者创建具体的事务管理实现
    return getDistributedTransactionProvider(config.getTransactionManager())
        .createDistributedTransactionAdmin(config); // 获取事务提供者并创建事务管理实例：先从配置中读取事务管理器类型名称，然后从缓存中查找对应的提供者实例，最后调用提供者的创建方法返回具体的DistributedTransactionAdmin实现
  }

  /**
   * Returns an instance of {@link TwoPhaseCommitTransactionManager}.
   *
   * @param config a database config
   * @return an instance of {@link TwoPhaseCommitTransactionManager}. If the transaction manager
   *     does not support the two-phase commit interface, returns {@code null}.
   */
  @Nullable
  public static TwoPhaseCommitTransactionManager createTwoPhaseCommitTransactionManager(
      DatabaseConfig config) { // 创建两阶段提交事务管理器实例：根据配置文件中的事务管理器类型名称从缓存中获取对应的提供者，并委托提供者创建两阶段提交事务管理器实现，如果提供者不支持则返回null
    return getDistributedTransactionProvider(config.getTransactionManager())
        .createTwoPhaseCommitTransactionManager(config); // 获取事务提供者并创建两阶段提交事务管理器实例：先从配置中读取事务管理器类型名称，然后从缓存中查找对应的提供者实例，最后调用提供者的创建方法返回具体的TwoPhaseCommitTransactionManager实现，可能返回null
  }

  private static DistributedTransactionProvider getDistributedTransactionProvider(String name) { // 获取分布式事务提供者：根据提供者名称从缓存中查找对应的事务提供者实例，内部辅助方法
    String lowerCaseName = name.toLowerCase(Locale.ROOT); // 将提供者名称转换为小写：确保查找时不区分大小写，Locale.ROOT保证跨平台一致性
    if (!DISTRIBUTED_TRANSACTION_PROVIDERS.containsKey(lowerCaseName)) { // 检查缓存中是否存在该提供者：如果不存在则抛出异常，防止使用不支持的事务管理器类型
      throw new IllegalArgumentException(
          CoreError.TRANSACTION_MANAGER_NOT_FOUND.buildMessage(name)); // 抛出非法参数异常：使用CoreError枚举构建错误消息，告知用户指定的事务管理器类型不存在
    }
    return DISTRIBUTED_TRANSACTION_PROVIDERS.get(lowerCaseName); // 返回对应的事务提供者实例：从缓存中获取并返回已加载的提供者实例
  }
}
