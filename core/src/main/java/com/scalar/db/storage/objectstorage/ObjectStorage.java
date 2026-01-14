package com.scalar.db.storage.objectstorage; // 定义ObjectStorage存储实现的包路径

import static com.scalar.db.util.ScalarDbUtils.copyAndPrepareForDynamicFiltering; // 导入用于复制和准备动态过滤的工具方法

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的测试可见性注解
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Mutation; // 导入变更操作基类API
import com.scalar.db.api.Put; // 导入插入操作API
import com.scalar.db.api.Result; // 导入结果API
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.Scanner; // 导入扫描器API
import com.scalar.db.common.AbstractDistributedStorage; // 导入分布式存储抽象基类
import com.scalar.db.common.CoreError; // 导入核心错误定义
import com.scalar.db.common.FilterableScanner; // 导入可过滤扫描器
import com.scalar.db.common.StorageInfoProvider; // 导入存储信息提供者
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器
import com.scalar.db.common.checker.OperationChecker; // 导入操作检查器
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import java.io.IOException; // 导入IO异常
import java.util.List; // 导入列表接口
import java.util.Optional; // 导入可选值容器
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂

public class ObjectStorage extends AbstractDistributedStorage { // ObjectStorage类：基于对象存储的分布式存储实现，提供对对象存储后端的统一访问接口
  private static final Logger logger = LoggerFactory.getLogger(ObjectStorage.class); // 日志记录器实例，用于记录ObjectStorage的运行日志

  private final ObjectStorageWrapper wrapper; // 对象存储包装器，封装了与底层对象存储系统的交互逻辑
  private final SelectStatementHandler selectStatementHandler; // 选择语句处理器，负责处理Get和Scan等查询操作
  private final MutateStatementHandler mutateStatementHandler; // 变更语句处理器，负责处理Put和Delete等写操作
  private final OperationChecker operationChecker; // 操作检查器，用于验证操作的有效性和完整性

  public ObjectStorage(DatabaseConfig databaseConfig) { // 构造函数：使用数据库配置初始化ObjectStorage实例
    super(databaseConfig); // 调用父类AbstractDistributedStorage的构造函数，初始化基础配置
    if (databaseConfig.isCrossPartitionScanOrderingEnabled()) { // 检查是否启用了跨分区扫描排序功能
      throw new IllegalArgumentException( // 如果启用了跨分区扫描排序，抛出异常，因为对象存储不支持该功能
          CoreError.OBJECT_STORAGE_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED.buildMessage());
    }
    ObjectStorageConfig objectStorageConfig = // 从数据库配置中提取对象存储特定的配置
        ObjectStorageUtils.getObjectStorageConfig(databaseConfig);
    wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用工厂模式创建对象存储包装器实例
    ObjectStorageAdmin admin = new ObjectStorageAdmin(wrapper, objectStorageConfig); // 创建对象存储管理器，用于管理表和命名空间
    TableMetadataManager metadataManager = // 创建表元数据管理器，用于缓存和获取表元数据
        new TableMetadataManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs());
    operationChecker = // 创建操作检查器，用于验证操作的正确性
        new ObjectStorageOperationChecker(
            databaseConfig, metadataManager, new StorageInfoProvider(admin));
    selectStatementHandler = new SelectStatementHandler(wrapper, metadataManager); // 创建选择语句处理器，处理查询操作
    mutateStatementHandler = new MutateStatementHandler(wrapper, metadataManager); // 创建变更语句处理器，处理写操作
    logger.info("ObjectStorage object is created properly"); // 记录ObjectStorage对象成功创建的日志
  }

  @VisibleForTesting // 标记为测试可见，允许单元测试访问此构造函数
  ObjectStorage( // 测试用构造函数：允许注入依赖项以便于单元测试
      DatabaseConfig databaseConfig, // 数据库配置
      ObjectStorageWrapper wrapper, // 对象存储包装器
      SelectStatementHandler selectStatementHandler, // 选择语句处理器
      MutateStatementHandler mutateStatementHandler, // 变更语句处理器
      OperationChecker operationChecker) { // 操作检查器
    super(databaseConfig); // 调用父类构造函数
    this.wrapper = wrapper; // 设置对象存储包装器
    this.selectStatementHandler = selectStatementHandler; // 设置选择语句处理器
    this.mutateStatementHandler = mutateStatementHandler; // 设置变更语句处理器
    this.operationChecker = operationChecker; // 设置操作检查器
  }

  @Override // 重写父类方法
  public Optional<Result> get(Get get) throws ExecutionException { // 执行获取操作，根据主键查询单条记录
    get = copyAndSetTargetToIfNot(get); // 复制Get操作并设置目标表（如果未设置）
    operationChecker.check(get); // 检查Get操作的有效性
    Scanner scanner = null; // 初始化扫描器为null
    try { // 开始try块，用于异常处理和资源清理
      if (get.getConjunctions().isEmpty()) { // 检查Get操作是否没有过滤条件
        scanner = selectStatementHandler.handle(get); // 如果没有过滤条件，直接处理Get操作
      } else { // 如果有过滤条件
        scanner = // 创建可过滤扫描器，支持动态过滤
            new FilterableScanner(
                get, selectStatementHandler.handle(copyAndPrepareForDynamicFiltering(get))); // 复制Get操作并准备动态过滤后处理
      }
      Optional<Result> result = scanner.one(); // 从扫描器中获取第一条结果
      if (!result.isPresent()) { // 如果结果不存在
        return Optional.empty(); // 返回空的Optional
      }
      if (scanner.one().isPresent()) { // 检查是否还有第二条结果
        throw new IllegalArgumentException( // 如果有多条结果，抛出异常，因为Get操作应该只返回一条记录
            CoreError.GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION.buildMessage(get));
      }
      return result; // 返回查询结果
    } finally { // finally块确保资源被释放
      if (scanner != null) { // 如果扫描器不为null
        try { // 尝试关闭扫描器
          scanner.close(); // 关闭扫描器，释放资源
        } catch (IOException e) { // 捕获IO异常
          logger.warn("Failed to close the scanner", e); // 记录关闭扫描器失败的警告日志
        }
      }
    }
  }

  @Override // 重写父类方法
  public Scanner scan(Scan scan) throws ExecutionException { // 执行扫描操作，查询多条记录
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作并设置目标表（如果未设置）
    operationChecker.check(scan); // 检查Scan操作的有效性
    if (scan.getConjunctions().isEmpty()) { // 检查Scan操作是否没有过滤条件
      return selectStatementHandler.handle(scan); // 如果没有过滤条件，直接处理Scan操作并返回扫描器
    } else { // 如果有过滤条件
      return new FilterableScanner( // 创建可过滤扫描器，支持动态过滤
          scan, selectStatementHandler.handle(copyAndPrepareForDynamicFiltering(scan))); // 复制Scan操作并准备动态过滤后处理
    }
  }

  @Override // 重写父类方法
  public void put(Put put) throws ExecutionException { // 执行插入操作，插入或更新单条记录
    put = copyAndSetTargetToIfNot(put); // 复制Put操作并设置目标表（如果未设置）
    operationChecker.check(put); // 检查Put操作的有效性
    mutateStatementHandler.handle(put); // 使用变更语句处理器处理Put操作
  }

  @Override // 重写父类方法
  public void put(List<Put> puts) throws ExecutionException { // 执行批量插入操作，插入或更新多条记录
    mutate(puts); // 调用mutate方法处理批量Put操作
  }

  @Override // 重写父类方法
  public void delete(Delete delete) throws ExecutionException { // 执行删除操作，删除单条记录
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete操作并设置目标表（如果未设置）
    operationChecker.check(delete); // 检查Delete操作的有效性
    mutateStatementHandler.handle(delete); // 使用变更语句处理器处理Delete操作
  }

  @Override // 重写父类方法
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量删除操作，删除多条记录
    mutate(deletes); // 调用mutate方法处理批量Delete操作
  }

  @Override // 重写父类方法
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量变更操作，处理Put和Delete的混合操作
    if (mutations.size() == 1) { // 检查是否只有一条变更操作
      Mutation mutation = mutations.get(0); // 获取第一条变更操作
      if (mutation instanceof Put) { // 如果是Put操作
        put((Put) mutation); // 调用单个put方法处理
        return; // 直接返回
      } else if (mutation instanceof Delete) { // 如果是Delete操作
        delete((Delete) mutation); // 调用单个delete方法处理
        return; // 直接返回
      }
    }
    mutations = copyAndSetTargetToIfNot(mutations); // 复制变更操作列表并设置目标表（如果未设置）
    operationChecker.check(mutations); // 检查所有变更操作的有效性
    mutateStatementHandler.handle(mutations); // 使用变更语句处理器处理批量变更操作
  }

  @Override // 重写父类方法
  public void close() { // 关闭ObjectStorage，释放相关资源
    try { // 尝试关闭对象存储包装器
      wrapper.close(); // 关闭对象存储包装器，释放底层连接等资源
    } catch (ObjectStorageWrapperException e) { // 捕获对象存储包装器异常
      logger.warn("Failed to close the ObjectStorageWrapper", e); // 记录关闭失败的警告日志
    }
  }
}