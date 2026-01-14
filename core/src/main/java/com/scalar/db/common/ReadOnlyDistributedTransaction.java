package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.CrudException;
import java.util.List;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public class ReadOnlyDistributedTransaction extends DecoratedDistributedTransaction { // 只读分布式事务装饰器类，用于包装底层分布式事务实例，拦截所有写入操作以实现只读事务语义，防止在只读事务中执行任何数据变更操作

  public ReadOnlyDistributedTransaction(DistributedTransaction transaction) { // 构造函数，接收一个分布式事务实例进行包装，初始化只读事务装饰器
    super(transaction); // 调用父类DecoratedDistributedTransaction的构造函数，将底层事务实例传递给父类进行初始化
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException { // 单个Put操作方法，已废弃，用于插入或更新单条记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行Put操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException { // 批量Put操作方法，已废弃，用于插入或更新多条记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行批量Put操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public void insert(Insert insert) throws CrudException { // 单个Insert操作方法，用于插入单条新记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行Insert操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException { // 单个Upsert操作方法，用于插入或更新记录（存在则更新，不存在则插入），在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行Upsert操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public void update(Update update) throws CrudException { // 单个Update操作方法，用于更新已存在的记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行Update操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public void delete(Delete delete) throws CrudException { // 单个Delete操作方法，用于删除单条记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行Delete操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 批量操作方法，用于执行一批操作（包括读取和变更），在只读事务中会过滤掉所有变更操作
    for (Operation operation : operations) { // 遍历操作列表中的每一个操作
      if (operation instanceof Mutation) { // 检查当前操作是否为变更操作（Mutation类型，包括Put、Insert、Update、Delete、Upsert等）
        throw new IllegalStateException( // 如果发现变更操作，抛出非法状态异常，阻止在只读事务中执行批量变更操作
            CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
      }
    }
    return super.batch(operations); // 如果所有操作都是只读操作，则调用父类的batch方法执行这些操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException { // 批量Delete操作方法，已废弃，用于删除多条记录，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行批量Delete操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 批量变更操作方法，用于执行多个变更操作，在只读事务中抛出异常
    throw new IllegalStateException( // 抛出非法状态异常，阻止在只读事务中执行批量变更操作
        CoreError.MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION.buildMessage(getId())); // 使用核心错误码构建错误消息，包含事务ID，明确指出只读事务不允许执行变更操作
  }
}
