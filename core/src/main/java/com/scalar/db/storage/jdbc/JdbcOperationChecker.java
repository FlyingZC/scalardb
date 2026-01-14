package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的所有实现类

import com.scalar.db.api.ScanAll; // 导入ScanAll操作类，用于全表扫描操作
import com.scalar.db.api.Selection; // 导入Selection操作类，用于选择操作
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，用于表的元数据信息
import com.scalar.db.common.StorageInfoProvider; // 导入StorageInfoProvider接口，用于提供存储信息
import com.scalar.db.common.TableMetadataManager; // 导入TableMetadataManager类，用于管理表元数据
import com.scalar.db.common.checker.OperationChecker; // 导入OperationChecker基类，用于操作验证
import com.scalar.db.config.DatabaseConfig; // 导入DatabaseConfig类，用于数据库配置
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制警告

public class JdbcOperationChecker extends OperationChecker { // JDBC操作检查器，继承自OperationChecker，专门用于JDBC存储的操作验证，负责检查JDBC相关的操作约束和限制
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于处理不同数据库引擎的特定逻辑，如MySQL、PostgreSQL等的差异处理

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，表示允许暴露可变对象引用
  public JdbcOperationChecker( // 构造函数，初始化JDBC操作检查器，接收数据库配置、表元数据管理器、存储信息提供者和数据库引擎策略
      DatabaseConfig config, // 数据库配置对象，包含连接信息、超时设置等配置参数
      TableMetadataManager tableMetadataManager, // 表元数据管理器，用于获取和管理表的元数据信息
      StorageInfoProvider storageInfoProvider, // 存储信息提供者，用于获取存储相关的信息
      RdbEngineStrategy rdbEngine) { // 关系型数据库引擎策略，用于处理不同数据库的特定行为
    super(config, tableMetadataManager, storageInfoProvider); // 调用父类OperationChecker的构造函数，初始化基础配置和管理器
    this.rdbEngine = rdbEngine; // 保存数据库引擎策略引用，用于后续的数据库特定检查
  }

  @Override // 覆盖父类方法，用于检查ScanAll操作的排序条件
  protected void checkOrderingsForScanAll(ScanAll scanAll, TableMetadata metadata) { // 检查全表扫描操作的排序条件是否支持，特别是跨分区扫描时对Blob列的排序限制
    super.checkOrderingsForScanAll(scanAll, metadata); // 调用父类的排序检查方法，执行基础的排序验证
    rdbEngine.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported(scanAll, metadata); // 使用数据库引擎策略检查跨分区扫描时是否对Blob列进行排序，如果不支持则抛出异常
  }

  @Override // 覆盖父类方法，用于检查Selection操作的连接条件
  protected void checkConjunctions(Selection selection, TableMetadata metadata) { // 检查选择操作的连接条件（AND条件组合）是否被数据库支持
    super.checkConjunctions(selection, metadata); // 调用父类的连接条件检查方法，执行基础的连接条件验证
    rdbEngine.throwIfConjunctionsColumnNotSupported(selection.getConjunctions(), metadata); // 使用数据库引擎策略检查连接条件中使用的列是否被支持，某些数据库可能不支持特定类型的列在WHERE条件中使用
  }
}
