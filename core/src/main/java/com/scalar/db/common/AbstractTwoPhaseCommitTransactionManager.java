package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TwoPhaseCommitTransaction;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.util.ScalarDbUtils;
import java.util.List;
import java.util.Optional;

public abstract class AbstractTwoPhaseCommitTransactionManager // 抽象类：两阶段提交事务管理器的基础实现，提供事务管理的核心骨架和通用功能，实现了TwoPhaseCommitTransactionManager接口，为具体的存储实现（如Cassandra、JDBC等）提供统一的事务管理抽象
    implements TwoPhaseCommitTransactionManager { // 实现事务管理器接口，定义了启动、恢复两阶段提交事务的标准契约

  private Optional<String> namespace; // 成员变量：可选的命名空间，用于在操作未指定命名空间时作为默认值，采用Optional包装以支持null值语义，表示操作的目标数据库命名空间
  private Optional<String> tableName; // 成员变量：可选的表名，用于在操作未指定表名时作为默认值，采用Optional包装以支持null值语义，表示操作的目标表名

  public AbstractTwoPhaseCommitTransactionManager(DatabaseConfig config) { // 构造函数：初始化两阶段提交事务管理器，从数据库配置中读取默认命名空间设置
    namespace = config.getDefaultNamespaceName(); // 从配置对象中获取默认命名空间名称，并将其设置为成员变量的初始值，作为后续操作的默认命名空间
    tableName = Optional.empty(); // 将表名初始化为空的Optional值，表示默认不设置表名，后续可以通过withTable方法动态设置
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 方法：同时设置默认命名空间和表名（已废弃，建议在操作中直接指定），用于简化批量操作时的目标设置
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间参数包装为Optional对象，允许传入null值，设置为当前管理器的默认命名空间
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名参数包装为Optional对象，允许传入null值，设置为当前管理器的默认表名
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 方法：设置默认命名空间（已废弃，建议在操作中直接指定），用于简化后续操作时的命名空间设置
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间参数包装为Optional对象，允许传入null值，更新当前管理器的默认命名空间
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 方法：获取当前设置的默认命名空间（已废弃），返回Optional包装的命名空间字符串，可能为空
    return namespace; // 返回当前管理器中存储的默认命名空间Optional对象
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 方法：设置默认表名（已废弃，建议在操作中直接指定），用于简化后续操作时的表名设置
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名参数包装为Optional对象，允许传入null值，更新当前管理器的默认表名
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 方法：获取当前设置的默认表名（已废弃），返回Optional包装的表名字符串，可能为空
    return tableName; // 返回当前管理器中存储的默认表名Optional对象
  }

  @Override
  public TwoPhaseCommitTransaction resume(String txId) throws TransactionNotFoundException { // 方法：恢复一个已存在但未完成的两阶段提交事务，通过事务ID重新获取事务对象以继续执行
    throw new UnsupportedOperationException("resume is not supported in this implementation"); // 抛出不支持操作异常，表明当前实现不支持事务恢复功能，子类可以覆盖此方法以提供具体实现
  }

  protected <T extends Operation> List<T> copyAndSetTargetToIfNot(List<T> operations) { // 方法：批量复制操作列表，如果操作未设置命名空间或表名，则使用管理器的默认值进行设置，确保所有操作都有明确的目标
    return ScalarDbUtils.copyAndSetTargetToIfNot(operations, namespace, tableName); // 调用工具类方法，传入操作列表、默认命名空间和默认表名，返回已设置目标的新操作列表
  }

  protected Get copyAndSetTargetToIfNot(Get get) { // 方法：复制Get操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(get, namespace, tableName); // 调用工具类方法，传入Get操作、默认命名空间和默认表名，返回已设置目标的新Get操作
  }

  protected Scan copyAndSetTargetToIfNot(Scan scan) { // 方法：复制Scan操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(scan, namespace, tableName); // 调用工具类方法，传入Scan操作、默认命名空间和默认表名，返回已设置目标的新Scan操作
  }

  protected Put copyAndSetTargetToIfNot(Put put) { // 方法：复制Put操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(put, namespace, tableName); // 调用工具类方法，传入Put操作、默认命名空间和默认表名，返回已设置目标的新Put操作
  }

  protected Delete copyAndSetTargetToIfNot(Delete delete) { // 方法：复制Delete操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(delete, namespace, tableName); // 调用工具类方法，传入Delete操作、默认命名空间和默认表名，返回已设置目标的新Delete操作
  }

  protected Insert copyAndSetTargetToIfNot(Insert insert) { // 方法：复制Insert操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(insert, namespace, tableName); // 调用工具类方法，传入Insert操作、默认命名空间和默认表名，返回已设置目标的新Insert操作
  }

  protected Upsert copyAndSetTargetToIfNot(Upsert upsert) { // 方法：复制Upsert操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(upsert, namespace, tableName); // 调用工具类方法，传入Upsert操作、默认命名空间和默认表名，返回已设置目标的新Upsert操作
  }

  protected Update copyAndSetTargetToIfNot(Update update) { // 方法：复制Update操作，如果该操作未设置命名空间或表名，则使用管理器的默认值进行设置
    return ScalarDbUtils.copyAndSetTargetToIfNot(update, namespace, tableName); // 调用工具类方法，传入Update操作、默认命名空间和默认表名，返回已设置目标的新Update操作
  }
}
