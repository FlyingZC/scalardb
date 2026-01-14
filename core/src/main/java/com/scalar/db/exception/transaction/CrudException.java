package com.scalar.db.exception.transaction;

import com.scalar.db.api.AuthAdmin;
import javax.annotation.Nullable;

/**
 * An exception thrown when a transaction CRUD operation fails due to transient or nontransient
 * faults. You can try retrying the transaction from the beginning, but the transaction may still
 * fail if the cause is nontransient.
 */ // 当事务 CRUD 操作因 transient(临时) 或 nontransient(永久) 故障而失败时抛出此异常，可以从头开始重试事务，但如果原因是 nontransient 的，事务可能仍然失败
public class CrudException extends TransactionException { // 事务 CRUD 操作异常类，继承自 TransactionException，用于表示在事务执行过程中 CRUD 操作失败的情况

  public CrudException(String message, String transactionId) { // 构造函数：接收错误消息和事务 ID，创建一个基本的 CRUD 异常
    super(message, transactionId); // 调用父类 TransactionException 的构造函数，传递错误消息和事务 ID
  }

  public CrudException(String message, Throwable cause, String transactionId) { // 构造函数：接收错误消息、原始异常原因和事务 ID，创建一个带有异常链的 CRUD 异常
    super(message, cause, transactionId); // 调用父类 TransactionException 的构造函数，传递错误消息、原始异常原因和事务 ID
  }

  public CrudException( // 构造函数：接收错误消息、事务 ID、认证错误标志、授权错误标志和所需权限，创建一个包含认证/授权信息的 CRUD 异常
      String message, // 错误消息，描述异常的详细信息
      @Nullable String transactionId, // 事务 ID，可为空，用于标识发生异常的事务
      boolean authenticationError, // 认证错误标志，表示是否为认证失败导致的异常
      boolean authorizationError, // 授权错误标志，表示是否为授权失败导致的异常
      @Nullable AuthAdmin.Privilege requiredPrivileges) { // 所需权限，可为空，表示执行该操作需要的权限类型
    super( // 调用父类 TransactionException 的构造函数，传递所有参数
        message, transactionId, authenticationError, authorizationError, false, requiredPrivileges); // 传递错误消息、事务 ID、认证错误、授权错误、isCommitConflict（设为 false）和所需权限
  }

  public CrudException( // 构造函数：接收错误消息、原始异常原因、事务 ID、认证错误标志、授权错误标志和所需权限，创建一个包含异常链和认证/授权信息的 CRUD 异常
      String message, // 错误消息，描述异常的详细信息
      Throwable cause, // 原始异常原因，用于构建异常链
      @Nullable String transactionId, // 事务 ID，可为空，用于标识发生异常的事务
      boolean authenticationError, // 认证错误标志，表示是否为认证失败导致的异常
      boolean authorizationError, // 授权错误标志，表示是否为授权失败导致的异常
      @Nullable AuthAdmin.Privilege requiredPrivileges) { // 所需权限，可为空，表示执行该操作需要的权限类型
    super( // 调用父类 TransactionException 的构造函数，传递所有参数
        message, // 错误消息
        cause, // 原始异常原因
        transactionId, // 事务 ID
        authenticationError, // 认证错误标志
        authorizationError, // 授权错误标志
        false, // isCommitConflict 标志，对于 CRUD 异常设为 false（表示不是提交冲突）
        requiredPrivileges); // 所需权限
  }
}
