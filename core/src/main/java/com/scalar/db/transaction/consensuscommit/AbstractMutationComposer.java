package com.scalar.db.transaction.consensuscommit;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public abstract class AbstractMutationComposer implements MutationComposer { // 抽象类：共识提交协议中的变更组合器，负责收集和组织事务执行过程中的变更操作（如Put、Delete等），为后续的提交和协调做准备
  protected final String id; // 事务标识符，用于唯一标识一个事务实例
  protected final List<Mutation> mutations; // 变更操作列表，存储当前事务中所有的变更操作（Put、Delete等）
  protected final long current; // 当前时间戳，用于记录事务开始或操作的时间，用于时间相关的逻辑判断
  protected final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，用于获取和管理表的元数据信息

  public AbstractMutationComposer(String id, TransactionTableMetadataManager tableMetadataManager) { // 构造函数：使用当前时间戳初始化变更组合器
    this.id = id; // 初始化事务标识符
    this.mutations = new ArrayList<>(); // 初始化空的变更操作列表
    this.current = System.currentTimeMillis(); // 获取当前系统时间作为时间戳
    this.tableMetadataManager = tableMetadataManager; // 初始化表元数据管理器
  }

  @VisibleForTesting
  AbstractMutationComposer(
      String id, long current, TransactionTableMetadataManager tableMetadataManager) { // 测试用构造函数：允许指定时间戳，便于测试时控制时间相关逻辑
    this.id = id; // 初始化事务标识符
    this.mutations = new ArrayList<>(); // 初始化空的变更操作列表
    this.current = current; // 使用指定的时间戳
    this.tableMetadataManager = tableMetadataManager; // 初始化表元数据管理器
  }

  @Override
  public List<Mutation> get() { // 获取当前收集的所有变更操作的不可变副本
    return ImmutableList.copyOf(mutations); // 返回变更列表的不可变副本，确保外部无法修改内部状态
  }

  static void setBeforeImageColumnsToNull(
      PutBuilder.Buildable putBuilder,
      Set<String> beforeImageColumnNames,
      TableMetadata tableMetadata) { // 静态工具方法：将前置镜像列的值设置为null，用于记录变更前的状态
    for (String beforeImageColumnName : beforeImageColumnNames) { // 遍历所有需要设置为null的前置镜像列名
      DataType columnDataType = tableMetadata.getColumnDataType(beforeImageColumnName); // 从表元数据中获取该列的数据类型
      switch (columnDataType) { // 根据数据类型选择对应的null值设置方法
        case BOOLEAN: // 布尔类型
          putBuilder.booleanValue(beforeImageColumnName, null); // 将布尔列值设置为null
          break; // 跳出switch
        case INT: // 整数类型
          putBuilder.intValue(beforeImageColumnName, null); // 将整数列值设置为null
          break; // 跳出switch
        case BIGINT: // 长整数类型
          putBuilder.bigIntValue(beforeImageColumnName, null); // 将长整数列值设置为null
          break; // 跳出switch
        case FLOAT: // 浮点类型
          putBuilder.floatValue(beforeImageColumnName, null); // 将浮点列值设置为null
          break; // 跳出switch
        case DOUBLE: // 双精度浮点类型
          putBuilder.doubleValue(beforeImageColumnName, null); // 将双精度浮点列值设置为null
          break; // 跳出switch
        case TEXT: // 文本类型
          putBuilder.textValue(beforeImageColumnName, null); // 将文本列值设置为null
          break; // 跳出switch
        case BLOB: // 二进制大对象类型
          putBuilder.blobValue(beforeImageColumnName, (byte[]) null); // 将二进制列值设置为null，需要显式类型转换
          break; // 跳出switch
        case DATE: // 日期类型
          putBuilder.dateValue(beforeImageColumnName, null); // 将日期列值设置为null
          break; // 跳出switch
        case TIME: // 时间类型
          putBuilder.timeValue(beforeImageColumnName, null); // 将时间列值设置为null
          break; // 跳出switch
        case TIMESTAMP: // 时间戳类型
          putBuilder.timestampValue(beforeImageColumnName, null); // 将时间戳列值设置为null
          break; // 跳出switch
        case TIMESTAMPTZ: // 带时区的时间戳类型
          putBuilder.timestampTZValue(beforeImageColumnName, null); // 将带时区的时间戳列值设置为null
          break; // 跳出switch
        default: // 未知数据类型
          throw new AssertionError("Unknown data type: " + columnDataType); // 抛出断言错误，表示遇到了未定义的数据类型
      }
    }
  }
}
