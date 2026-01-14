package com.scalar.db.common;

import static com.google.common.base.Preconditions.checkArgument;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.util.ScalarDbUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public abstract class AbstractDistributedTransaction implements DistributedTransaction { // 分布式事务抽象基类，实现了DistributedTransaction接口，提供事务操作的通用实现和命名空间/表名管理功能

  private Optional<String> namespace; // 存储当前事务的命名空间，使用Optional包装以支持null值，用于在操作未指定命名空间时提供默认值
  private Optional<String> tableName; // 存储当前事务的表名，使用Optional包装以支持null值，用于在操作未指定表名时提供默认值

  public AbstractDistributedTransaction() { // 构造函数，初始化事务对象，将命名空间和表名设置为空Optional
    namespace = Optional.empty(); // 初始化命名空间为空Optional，表示未设置默认命名空间
    tableName = Optional.empty(); // 初始化表名为空Optional，表示未设置默认表名
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 已废弃：同时设置命名空间和表名作为默认值，3.6.0版本废弃，5.0.0版本将移除
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，允许传入null
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，允许传入null
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 已废弃：设置默认命名空间，3.6.0版本废弃，5.0.0版本将移除
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，允许传入null
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 已废弃：获取当前设置的默认命名空间，3.6.0版本废弃，5.0.0版本将移除
    return namespace; // 返回当前存储的命名空间Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 已废弃：设置默认表名，3.6.0版本废弃，5.0.0版本将移除
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，允许传入null
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 已废弃：获取当前设置的默认表名，3.6.0版本废弃，5.0.0版本将移除
    return tableName; // 返回当前存储的表名Optional
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 批量执行变更操作（Put/Delete/Insert/Upsert/Update），根据操作类型分发给对应的方法
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表是否为空，为空则抛出IllegalArgumentException
    for (Mutation mutation : mutations) { // 遍历所有变更操作
      if (mutation instanceof Put) { // 如果是Put操作
        put((Put) mutation); // 调用put方法执行插入或更新操作
      } else if (mutation instanceof Delete) { // 如果是Delete操作
        delete((Delete) mutation); // 调用delete方法执行删除操作
      } else if (mutation instanceof Insert) { // 如果是Insert操作
        insert((Insert) mutation); // 调用insert方法执行插入操作
      } else if (mutation instanceof Upsert) { // 如果是Upsert操作
        upsert((Upsert) mutation); // 调用upsert方法执行插入或更新操作
      } else { // 其他情况
        assert mutation instanceof Update; // 断言是Update操作
        update((Update) mutation); // 调用update方法执行更新操作
      }
    }
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 批量执行混合操作（Get/Scan/Put/Insert/Upsert/Update/Delete），返回每个操作的结果
    checkArgument(!operations.isEmpty(), CoreError.EMPTY_OPERATIONS_SPECIFIED.buildMessage()); // 检查操作列表是否为空，为空则抛出IllegalArgumentException
    List<BatchResult> ret = new ArrayList<>(); // 创建结果列表用于存储每个操作的批量结果
    for (Operation operation : operations) { // 遍历所有操作
      if (operation instanceof Get) { // 如果是Get操作
        Optional<Result> result = get((Get) operation); // 执行get查询，返回Optional包装的结果
        ret.add(new BatchResultImpl(result)); // 将查询结果包装为BatchResultImpl并添加到结果列表
      } else if (operation instanceof Scan) { // 如果是Scan操作
        List<Result> results = scan((Scan) operation); // 执行scan查询，返回结果列表
        ret.add(new BatchResultImpl(results)); // 将扫描结果列表包装为BatchResultImpl并添加到结果列表
      } else if (operation instanceof Put) { // 如果是Put操作
        put((Put) operation); // 执行put操作
        ret.add(BatchResultImpl.PUT_BATCH_RESULT); // 添加Put操作的批量结果常量
      } else if (operation instanceof Insert) { // 如果是Insert操作
        insert((Insert) operation); // 执行insert操作
        ret.add(BatchResultImpl.INSERT_BATCH_RESULT); // 添加Insert操作的批量结果常量
      } else if (operation instanceof Upsert) { // 如果是Upsert操作
        upsert((Upsert) operation); // 执行upsert操作
        ret.add(BatchResultImpl.UPSERT_BATCH_RESULT); // 添加Upsert操作的批量结果常量
      } else if (operation instanceof Update) { // 如果是Update操作
        update((Update) operation); // 执行update操作
        ret.add(BatchResultImpl.UPDATE_BATCH_RESULT); // 添加Update操作的批量结果常量
      } else if (operation instanceof Delete) { // 如果是Delete操作
        delete((Delete) operation); // 执行delete操作
        ret.add(BatchResultImpl.DELETE_BATCH_RESULT); // 添加Delete操作的批量结果常量
      } else { // 其他情况
        throw new AssertionError("Unknown operation: " + operation); // 抛出断言错误，表示遇到未知操作类型
      }
    }
    return ret; // 返回批量操作结果列表
  }

  protected <T extends Operation> List<T> copyAndSetTargetToIfNot(List<T> operations) { // 复制操作列表，如果操作未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(operations, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Get copyAndSetTargetToIfNot(Get get) { // 复制Get操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(get, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Scan copyAndSetTargetToIfNot(Scan scan) { // 复制Scan操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(scan, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Put copyAndSetTargetToIfNot(Put put) { // 复制Put操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(put, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Delete copyAndSetTargetToIfNot(Delete delete) { // 复制Delete操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(delete, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Insert copyAndSetTargetToIfNot(Insert insert) { // 复制Insert操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(insert, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Upsert copyAndSetTargetToIfNot(Upsert upsert) { // 复制Upsert操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(upsert, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }

  protected Update copyAndSetTargetToIfNot(Update update) { // 复制Update操作，如果未设置命名空间或表名，则使用当前事务的默认值
    return ScalarDbUtils.copyAndSetTargetToIfNot(update, namespace, tableName); // 调用ScalarDbUtils工具方法执行复制和目标设置
  }
}
