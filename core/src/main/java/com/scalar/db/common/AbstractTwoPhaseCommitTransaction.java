package com.scalar.db.common;

import static com.google.common.base.Preconditions.checkArgument;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TwoPhaseCommitTransaction;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.util.ScalarDbUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public abstract class AbstractTwoPhaseCommitTransaction implements TwoPhaseCommitTransaction { // 抽象基类，实现两阶段提交事务接口，提供事务操作的通用实现和目标命名空间/表的设置功能

  private Optional<String> namespace; // 可选的命名空间字段，用于存储当前操作的命名空间
  private Optional<String> tableName; // 可选的表名字段，用于存储当前操作的表名

  public AbstractTwoPhaseCommitTransaction() { // 构造函数，初始化命名空间和表名为空Optional
    namespace = Optional.empty(); // 将命名空间初始化为空Optional
    tableName = Optional.empty(); // 将表名初始化为空Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 已废弃方法：同时设置命名空间和表名，用于向后兼容
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，如果为null则为空Optional
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，如果为null则为空Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 已废弃方法：设置命名空间，用于向后兼容
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，如果为null则为空Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 已废弃方法：获取当前设置的命名空间
    return namespace; // 返回命名空间Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 已废弃方法：设置表名，用于向后兼容
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，如果为null则为空Optional
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 已废弃方法：获取当前设置的表名
    return tableName; // 返回表名Optional
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 批量执行变更操作，支持Put、Delete、Insert、Upsert和Update
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表不为空，否则抛出异常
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
  public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 批量执行混合操作，支持读和写操作
    checkArgument(!operations.isEmpty(), CoreError.EMPTY_OPERATIONS_SPECIFIED.buildMessage()); // 检查操作列表不为空，否则抛出异常
    List<BatchResult> ret = new ArrayList<>(); // 创建结果列表用于存储批量操作的结果
    for (Operation operation : operations) { // 遍历所有操作
      if (operation instanceof Get) { // 如果是Get操作
        Optional<Result> result = get((Get) operation); // 执行get操作并获取结果
        ret.add(new BatchResultImpl(result)); // 将get结果封装为BatchResult并添加到结果列表
      } else if (operation instanceof Scan) { // 如果是Scan操作
        List<Result> results = scan((Scan) operation); // 执行scan操作并获取结果列表
        ret.add(new BatchResultImpl(results)); // 将scan结果列表封装为BatchResult并添加到结果列表
      } else if (operation instanceof Put) { // 如果是Put操作
        put((Put) operation); // 执行put操作
        ret.add(BatchResultImpl.PUT_BATCH_RESULT); // 添加Put操作的预定义结果到结果列表
      } else if (operation instanceof Insert) { // 如果是Insert操作
        insert((Insert) operation); // 执行insert操作
        ret.add(BatchResultImpl.INSERT_BATCH_RESULT); // 添加Insert操作的预定义结果到结果列表
      } else if (operation instanceof Upsert) { // 如果是Upsert操作
        upsert((Upsert) operation); // 执行upsert操作
        ret.add(BatchResultImpl.UPSERT_BATCH_RESULT); // 添加Upsert操作的预定义结果到结果列表
      } else if (operation instanceof Update) { // 如果是Update操作
        update((Update) operation); // 执行update操作
        ret.add(BatchResultImpl.UPDATE_BATCH_RESULT); // 添加Update操作的预定义结果到结果列表
      } else if (operation instanceof Delete) { // 如果是Delete操作
        delete((Delete) operation); // 执行delete操作
        ret.add(BatchResultImpl.DELETE_BATCH_RESULT); // 添加Delete操作的预定义结果到结果列表
      } else { // 其他情况
        throw new AssertionError("Unknown operation: " + operation); // 抛出断言错误，表示遇到未知操作类型
      }
    }
    return ret; // 返回批量操作的结果列表
  }

  protected <T extends Operation> List<T> copyAndSetTargetToIfNot(List<T> operations) { // 如果操作列表中的操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(operations, namespace, tableName); // 调用ScalarDbUtils工具方法复制操作并设置目标
  }

  protected Get copyAndSetTargetToIfNot(Get get) { // 如果Get操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(get, namespace, tableName); // 调用ScalarDbUtils工具方法复制Get操作并设置目标
  }

  protected Scan copyAndSetTargetToIfNot(Scan scan) { // 如果Scan操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(scan, namespace, tableName); // 调用ScalarDbUtils工具方法复制Scan操作并设置目标
  }

  protected Put copyAndSetTargetToIfNot(Put put) { // 如果Put操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(put, namespace, tableName); // 调用ScalarDbUtils工具方法复制Put操作并设置目标
  }

  protected Delete copyAndSetTargetToIfNot(Delete delete) { // 如果Delete操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(delete, namespace, tableName); // 调用ScalarDbUtils工具方法复制Delete操作并设置目标
  }

  protected Insert copyAndSetTargetToIfNot(Insert insert) { // 如果Insert操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(insert, namespace, tableName); // 调用ScalarDbUtils工具方法复制Insert操作并设置目标
  }

  protected Upsert copyAndSetTargetToIfNot(Upsert upsert) { // 如果Upsert操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(upsert, namespace, tableName); // 调用ScalarDbUtils工具方法复制Upsert操作并设置目标
  }

  protected Update copyAndSetTargetToIfNot(Update update) { // 如果Update操作未设置目标命名空间和表名，则复制并设置它们
    return ScalarDbUtils.copyAndSetTargetToIfNot(update, namespace, tableName); // 调用ScalarDbUtils工具方法复制Update操作并设置目标
  }
}