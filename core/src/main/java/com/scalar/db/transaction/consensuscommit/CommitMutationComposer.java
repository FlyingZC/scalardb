package com.scalar.db.transaction.consensuscommit; // 声明包名，属于共识提交事务模块

import static com.scalar.db.transaction.consensuscommit.Attribute.COMMITTED_AT; // 导入提交时间属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 导入事务ID属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE; // 导入事务状态属性常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getTransactionTableMetadata; // 导入获取事务表元数据的工具方法

import com.google.common.annotations.VisibleForTesting; // 导入Google的测试可见性注解
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建条件表达式
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作接口
import com.scalar.db.api.DeleteBuilder; // 导入删除操作构建器接口
import com.scalar.db.api.Mutation; // 导入变更操作接口（Put和Delete的父接口）
import com.scalar.db.api.Operation; // 导入操作基类接口
import com.scalar.db.api.Put; // 导入插入/更新操作接口
import com.scalar.db.api.PutBuilder; // 导入插入/更新操作构建器接口
import com.scalar.db.api.Selection; // 导入查询操作接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类
import java.util.LinkedHashSet; // 导入LinkedHashSet集合类
import java.util.Optional; // 导入Optional容器类
import javax.annotation.Nullable; // 导入可空注解
import javax.annotation.concurrent.NotThreadSafe; // 导入非线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@NotThreadSafe // 标记该类不是线程安全的，不能在多线程环境下并发使用
public class CommitMutationComposer extends AbstractMutationComposer { // 提交变更组合器，负责为事务提交阶段构建相应的Put和Delete变更操作，继承自抽象变更组合器基类
  private static final Logger logger = LoggerFactory.getLogger(CommitMutationComposer.class); // 声明日志记录器，用于记录提交过程中的调试信息和异常情况

  public CommitMutationComposer(String id, TransactionTableMetadataManager tableMetadataManager) { // 公共构造函数，使用当前时间戳初始化提交变更组合器
    super(id, tableMetadataManager); // 调用父类构造函数，传入事务ID和表元数据管理器
  }

  @VisibleForTesting // 标记该构造函数仅在测试时可见，用于单元测试中指定时间戳
  CommitMutationComposer( // 测试专用构造函数，允许指定当前时间戳
      String id, long current, TransactionTableMetadataManager tableMetadataManager) { // 接收事务ID、指定的时间戳和表元数据管理器参数
    super(id, current, tableMetadataManager); // 调用父类构造函数，传入事务ID、指定的时间戳和表元数据管理器
  }

  @Override // 标记重写父类方法，添加基础操作到变更列表
  public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException { // 根据操作类型分发到相应的处理方法，接收基础操作和可选的事务结果参数
    if (base instanceof Put) { // 判断操作是否为Put类型
      // for usual commit
      add((Put) base, result); // 调用Put处理方法，用于正常提交流程
    } else if (base instanceof Delete) { // 判断操作是否为Delete类型
      // for usual commit
      add((Delete) base, result); // 调用Delete处理方法，用于正常提交流程
    } else { // Selection // 否则为Selection类型（查询操作）
      assert base instanceof Selection; // 断言操作确实是Selection类型，用于开发时检查
      add((Selection) base, result); // 调用Selection处理方法，用于延迟恢复的前滚操作
    }
  }

  private void add(Put base, @Nullable TransactionResult result) throws ExecutionException { // 处理Put操作，构建提交用的Put变更
    mutations.add(composePut(base, result)); // 调用composePut方法构建Put变更，并添加到变更列表中
  }

  private void add(Delete base, @Nullable TransactionResult result) throws ExecutionException { // 处理Delete操作，构建提交用的Delete变更
    mutations.add(composeDelete(base, result)); // 调用composeDelete方法构建Delete变更，并添加到变更列表中
  }

  private void add(Selection base, @Nullable TransactionResult result) throws ExecutionException { // 处理Selection操作，用于延迟恢复场景下的前滚操作
    if (result == null) { // 检查事务结果是否为空
      throw new AssertionError( // 抛出断言错误，因为EXTRA_WRITE策略已被删除
          "This path should not be reached since the EXTRA_WRITE strategy is deleted"); // 错误消息表明该路径不应该被执行
    } else if (result.getState().equals(TransactionState.PREPARED)) { // 检查事务状态是否为PREPARED
      // for rollforward in lazy recovery
      mutations.add(composePut(base, result)); // 构建Put变更用于延迟恢复中的前滚操作
    } else if (result.getState().equals(TransactionState.DELETED)) { // 检查事务状态是否为DELETED
      // for rollforward in lazy recovery
      mutations.add(composeDelete(base, result)); // 构建Delete变更用于延迟恢复中的前滚操作
    } else { // 其他状态情况
      assert result.getState().equals(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
      logger.debug( // 记录调试日志
          "The record was committed by the originated one " // 日志消息说明记录已被原事务提交
              + "or rolled forward by another transaction: {}", // 或被另一个事务前滚
          result); // 输出事务结果详情
    }
  }

  private Put composePut(Operation base, @Nullable TransactionResult result) // 构建用于提交的Put操作，将记录状态从PREPARED更新为COMMITTED
      throws ExecutionException { // 可能抛出存储执行异常
    PutBuilder.Buildable putBuilder = // 声明Put构建器
        Put.newBuilder() // 创建Put构建器实例
            .namespace(base.forNamespace().get()) // 设置命名空间
            .table(base.forTable().get()) // 设置表名
            .partitionKey(getPartitionKey(base, result)) // 设置分区键
            .condition( // 设置条件表达式，确保只更新PREPARED状态的记录
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(id)) // 条件1：事务ID匹配
                    .and( // 与条件
                        ConditionBuilder.column(STATE) // 条件2：状态字段
                            .isEqualToInt(TransactionState.PREPARED.get())) // 等于PREPARED状态
                    .build()) // 构建条件表达式
            .bigIntValue(COMMITTED_AT, current) // 设置提交时间戳字段
            .intValue(STATE, TransactionState.COMMITTED.get()) // 设置状态字段为COMMITTED
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性
    getClusteringKey(base, result).ifPresent(putBuilder::clusteringKey); // 如果存在聚类键则设置

    // Set before image columns to null
    if (result != null) { // 检查事务结果是否存在
      TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
          getTransactionTableMetadata(tableMetadataManager, base); // 通过表元数据管理器获取
      LinkedHashSet<String> beforeImageColumnNames = // 获取前置镜像列名集合
          transactionTableMetadata.getBeforeImageColumnNames(); // 从事务表元数据中获取
      TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata(); // 获取基础表元数据
      setBeforeImageColumnsToNull(putBuilder, beforeImageColumnNames, tableMetadata); // 将前置镜像列设置为null
    }

    return putBuilder.build(); // 构建并返回Put操作
  }

  private Delete composeDelete(Operation base, @Nullable TransactionResult result) // 构建用于提交的Delete操作，删除状态为DELETED的记录
      throws ExecutionException { // 可能抛出存储执行异常
    DeleteBuilder.Buildable deleteBuilder = // 声明Delete构建器
        Delete.newBuilder() // 创建Delete构建器实例
            .namespace(base.forNamespace().get()) // 设置命名空间
            .table(base.forTable().get()) // 设置表名
            .partitionKey(getPartitionKey(base, result)) // 设置分区键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件表达式，确保只删除DELETED状态的记录
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(id)) // 条件1：事务ID匹配
                    .and( // 与条件
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 条件2：状态等于DELETED
                    .build()); // 构建条件表达式
    getClusteringKey(base, result).ifPresent(deleteBuilder::clusteringKey); // 如果存在聚类键则设置

    return deleteBuilder.build(); // 构建并返回Delete操作
  }

  private Key getPartitionKey(Operation base, @Nullable TransactionResult result) // 获取操作的分区键，支持Mutation和Selection两种类型
      throws ExecutionException { // 可能抛出存储执行异常
    if (base instanceof Mutation) { // 判断操作是否为Mutation（Put或Delete）
      // for usual commit
      return base.getPartitionKey(); // 直接从Mutation中获取分区键，用于正常提交流程
    } else { // 否则为Selection类型
      assert base instanceof Selection; // 断言操作确实是Selection类型
      if (result != null) { // 检查事务结果是否存在
        // for rollforward in lazy recovery
        TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
            getTransactionTableMetadata(tableMetadataManager, base); // 通过表元数据管理器获取
        return ScalarDbUtils.getPartitionKey(result, transactionTableMetadata.getTableMetadata()); // 从事务结果中提取分区键，用于延迟恢复的前滚操作
      } else { // 事务结果为空的情况
        throw new AssertionError( // 抛出断言错误，因为EXTRA_WRITE策略已被删除
            "This path should not be reached since the EXTRA_WRITE strategy is deleted"); // 错误消息表明该路径不应该被执行
      }
    }
  }

  private Optional<Key> getClusteringKey(Operation base, @Nullable TransactionResult result) // 获取操作的聚类键，支持Mutation和Selection两种类型，返回Optional包装
      throws ExecutionException { // 可能抛出存储执行异常
    if (base instanceof Mutation) { // 判断操作是否为Mutation（Put或Delete）
      // for usual commit
      return base.getClusteringKey(); // 直接从Mutation中获取聚类键，用于正常提交流程
    } else { // 否则为Selection类型
      assert base instanceof Selection; // 断言操作确实是Selection类型
      if (result != null) { // 检查事务结果是否存在
        // for rollforward in lazy recovery
        TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
            getTransactionTableMetadata(tableMetadataManager, base); // 通过表元数据管理器获取
        return ScalarDbUtils.getClusteringKey(result, transactionTableMetadata.getTableMetadata()); // 从事务结果中提取聚类键，用于延迟恢复的前滚操作
      } else { // 事务结果为空的情况
        throw new AssertionError( // 抛出断言错误，因为EXTRA_WRITE策略已被删除
            "This path should not be reached since the EXTRA_WRITE strategy is deleted"); // 错误消息表明该路径不应该被执行
      }
    }
  }
} // 类结束
