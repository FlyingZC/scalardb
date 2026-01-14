package com.scalar.db.storage.multistorage; // 多存储实现的包声明，用于支持将多个存储实例组合在一起

import static com.google.common.base.Preconditions.checkArgument; // 导入Google Guava的参数校验工具，用于前置条件检查

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的注解，用于标记测试可见的方法
import com.google.inject.Inject; // 导入Google Guice的依赖注入注解，用于构造函数注入
import com.scalar.db.api.Delete; // 导入ScalarDB的删除操作接口
import com.scalar.db.api.DistributedStorage; // 导入ScalarDB的分布式存储接口
import com.scalar.db.api.Get; // 导入ScalarDB的获取操作接口
import com.scalar.db.api.Mutation; // 导入ScalarDB的变更操作接口
import com.scalar.db.api.Operation; // 导入ScalarDB的操作基类接口
import com.scalar.db.api.Put; // 导入ScalarDB的写入操作接口
import com.scalar.db.api.Result; // 导入ScalarDB的结果接口
import com.scalar.db.api.Scan; // 导入ScalarDB的扫描操作接口
import com.scalar.db.api.Scanner; // 导入ScalarDB的扫描器接口
import com.scalar.db.common.AbstractDistributedStorage; // 导入ScalarDB的分布式存储抽象基类
import com.scalar.db.common.CoreError; // 导入ScalarDB的核心错误枚举
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常
import com.scalar.db.service.StorageFactory; // 导入ScalarDB的存储工厂类，用于创建存储实例
import java.util.ArrayList; // 导入Java的动态数组列表类
import java.util.HashMap; // 导入Java的哈希映射类
import java.util.List; // 导入Java的列表接口
import java.util.Map; // 导入Java的映射接口
import java.util.Optional; // 导入Java的可选值容器类
import javax.annotation.concurrent.ThreadSafe; // 导入Java的线程安全注解，表示类是线程安全的

/**
 * A storage implementation with multi-storage for {@link DistributedStorage}. // 多存储实现的类文档注释，说明这是DistributedStorage的多存储实现
 *
 * <p>This storage implementation holds multiple storage instances. It chooses a storage instance on // 该存储实现持有多个存储实例，它根据指定的配置和给定的操作来选择一个存储实例
 * the basis of the specified configuration and a given operation.
 *
 * @author Toshihiro Suzuki // 作者信息
 */
@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class MultiStorage extends AbstractDistributedStorage { // MultiStorage类声明，继承AbstractDistributedStorage抽象基类，实现多存储功能

  /** @deprecated Will be removed in 5.0.0. */ // 标记该字段已过时，将在5.0.0版本中移除
  @Deprecated private final Map<String, DistributedStorage> tableStorageMap; // 表名到存储实例的映射表（已弃用），用于根据完整表名选择存储

  private final Map<String, DistributedStorage> namespaceStorageMap; // 命名空间到存储实例的映射表，用于根据命名空间选择存储
  private final DistributedStorage defaultStorage; // 默认存储实例，当没有匹配的表或命名空间映射时使用
  private final List<DistributedStorage> storages; // 所有存储实例的列表，用于在关闭时统一清理资源

  @Inject // 使用Guice依赖注入的构造函数注解
  public MultiStorage(DatabaseConfig databaseConfig) { // MultiStorage构造函数，接收数据库配置对象
    super(databaseConfig); // 调用父类AbstractDistributedStorage的构造函数，初始化基础配置
    MultiStorageConfig config = new MultiStorageConfig(databaseConfig); // 创建多存储配置对象，解析数据库配置中的多存储相关配置

    storages = new ArrayList<>(); // 初始化存储实例列表，用于保存所有创建的存储实例
    Map<String, DistributedStorage> nameStorageMap = new HashMap<>(); // 创建存储名称到存储实例的临时映射，用于在表和命名空间配置中引用
    config // 获取配置对象
        .getDatabasePropertiesMap() // 获取所有存储名称到数据库属性的映射
        .forEach( // 遍历每个存储配置
            (storageName, properties) -> { // 对每个存储名称和属性执行以下操作
              StorageFactory factory = StorageFactory.create(properties); // 根据属性创建存储工厂实例
              DistributedStorage storage = factory.getStorage(); // 通过工厂获取分布式存储实例
              nameStorageMap.put(storageName, storage); // 将存储名称和存储实例存入临时映射
              storages.add(storage); // 将存储实例添加到存储列表中，用于后续资源管理
            });

    tableStorageMap = new HashMap<>(); // 初始化表名到存储实例的映射表
    config // 获取配置对象
        .getTableStorageMap() // 获取表名到存储名称的映射配置
        .forEach( // 遍历每个表配置
            (table, storageName) -> tableStorageMap.put(table, nameStorageMap.get(storageName))); // 将表名和对应的存储实例存入表映射表

    namespaceStorageMap = new HashMap<>(); // 初始化命名空间到存储实例的映射表
    config // 获取配置对象
        .getNamespaceStorageMap() // 获取命名空间到存储名称的映射配置
        .forEach( // 遍历每个命名空间配置
            (table, storageName) -> // 对每个命名空间和存储名称执行以下操作
                namespaceStorageMap.put(table, nameStorageMap.get(storageName))); // 将命名空间和对应的存储实例存入命名空间映射表

    defaultStorage = nameStorageMap.get(config.getDefaultStorage()); // 根据配置的默认存储名称，从名称映射中获取默认存储实例
  }

  @VisibleForTesting // 标记该构造函数仅用于测试
  MultiStorage( // 测试用构造函数，允许直接注入存储实例映射
      DatabaseConfig databaseConfig, // 数据库配置对象
      Map<String, DistributedStorage> tableStorageMap, // 表名到存储实例的映射表
      Map<String, DistributedStorage> namespaceStorageMap, // 命名空间到存储实例的映射表
      DistributedStorage defaultStorage) { // 默认存储实例
    super(databaseConfig); // 调用父类构造函数，初始化基础配置
    this.tableStorageMap = tableStorageMap; // 设置表名映射表
    this.namespaceStorageMap = namespaceStorageMap; // 设置命名空间映射表
    this.defaultStorage = defaultStorage; // 设置默认存储实例
    storages = null; // 测试构造函数不管理存储列表，设为null
  }

  @Override // 重写父类AbstractDistributedStorage的get方法
  public Optional<Result> get(Get get) throws ExecutionException { // 执行获取操作，返回可选的结果对象
    get = copyAndSetTargetToIfNot(get); // 如果Get操作没有设置目标，则复制并设置目标
    return getStorage(get).get(get); // 根据操作获取对应的存储实例，并执行获取操作
  }

  @Override // 重写父类AbstractDistributedStorage的scan方法
  public Scanner scan(Scan scan) throws ExecutionException { // 执行扫描操作，返回扫描器对象
    scan = copyAndSetTargetToIfNot(scan); // 如果Scan操作没有设置目标，则复制并设置目标
    return getStorage(scan).scan(scan); // 根据操作获取对应的存储实例，并执行扫描操作
  }

  @Override // 重写父类AbstractDistributedStorage的put方法
  public void put(Put put) throws ExecutionException { // 执行单个写入操作
    put = copyAndSetTargetToIfNot(put); // 如果Put操作没有设置目标，则复制并设置目标
    getStorage(put).put(put); // 根据操作获取对应的存储实例，并执行写入操作
  }

  @Override // 重写父类AbstractDistributedStorage的批量put方法
  public void put(List<Put> puts) throws ExecutionException { // 执行批量写入操作
    mutate(puts); // 调用通用的mutate方法处理批量写入操作
  }

  @Override // 重写父类AbstractDistributedStorage的delete方法
  public void delete(Delete delete) throws ExecutionException { // 执行单个删除操作
    delete = copyAndSetTargetToIfNot(delete); // 如果Delete操作没有设置目标，则复制并设置目标
    getStorage(delete).delete(delete); // 根据操作获取对应的存储实例，并执行删除操作
  }

  @Override // 重写父类AbstractDistributedStorage的批量delete方法
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量删除操作
    mutate(deletes); // 调用通用的mutate方法处理批量删除操作
  }

  @Override // 重写父类AbstractDistributedStorage的mutate方法
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量变更操作（包括Put和Delete）
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表不为空，否则抛出异常
    if (mutations.size() == 1) { // 如果只有一个变更操作
      Mutation mutation = mutations.get(0); // 获取该变更操作
      if (mutation instanceof Put) { // 如果是Put操作
        put((Put) mutation); // 调用单个put方法处理
        return; // 返回，结束方法执行
      } else if (mutation instanceof Delete) { // 如果是Delete操作
        delete((Delete) mutation); // 调用单个delete方法处理
        return; // 返回，结束方法执行
      }
    }

    mutations = copyAndSetTargetToIfNot(mutations); // 如果变更列表没有设置目标，则复制并设置目标
    getStorage(mutations.get(0)).mutate(mutations); // 根据第一个操作获取对应的存储实例，并执行批量变更操作
  }

  private DistributedStorage getStorage(Operation operation) { // 根据操作获取对应的存储实例的私有方法
    assert operation.forFullTableName().isPresent() && operation.forNamespace().isPresent(); // 断言操作包含完整表名和命名空间信息

    String fullTaleName = operation.forFullTableName().get(); // 获取操作的完整表名
    DistributedStorage storage = tableStorageMap.get(fullTaleName); // 根据完整表名从表映射表中查找存储实例
    if (storage != null) { // 如果找到了对应的存储实例
      return storage; // 返回该存储实例
    }
    String namespace = operation.forNamespace().get(); // 获取操作的命名空间
    storage = namespaceStorageMap.get(namespace); // 根据命名空间从命名空间映射表中查找存储实例
    return storage != null ? storage : defaultStorage; // 如果找到了存储实例则返回，否则返回默认存储实例
  }

  @Override // 重写父类AbstractDistributedStorage的close方法
  public void close() { // 关闭所有存储实例，释放资源
    for (DistributedStorage storage : storages) { // 遍历所有存储实例
      storage.close(); // 关闭每个存储实例
    }
  }
}