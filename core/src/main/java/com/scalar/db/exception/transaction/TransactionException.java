package com.scalar.db.exception.transaction;

import com.scalar.db.api.AuthAdmin;
import java.util.Optional;
import javax.annotation.Nullable;

/** Base class for all exceptions thrown by the Transaction API. */ // 事务API抛出的所有异常的基类，用于封装事务操作中发生的错误信息，包括事务ID、认证错误、授权错误等上下文信息
public class TransactionException extends Exception { // 事务异常基类，继承自Exception，为ScalarDB分布式事务框架提供统一的异常处理机制，支持携带事务ID和权限相关的错误信息

  @Nullable private final String transactionId; // 关联的事务ID，可为空，用于标识抛出异常的具体事务实例，便于问题追踪和日志记录
  private final boolean authenticationError; // 认证错误标志，标识该异常是否由身份认证失败引起，如用户凭证无效等
  private final boolean authorizationError; // 授权错误标志，标识该异常是否由权限不足引起，如用户无权执行特定操作
  private final boolean superuserRequired; // 超级用户权限要求标志，标识该操作是否需要超级用户权限才能执行
  @Nullable private final AuthAdmin.Privilege requiredPrivilege; // 执行操作所需的权限类型，可为空，基于AuthAdmin.Privilege枚举定义，用于细化权限控制粒度

  public TransactionException(String message, @Nullable String transactionId) { // 构造函数：仅包含错误消息和事务ID的简化版本，用于快速创建不带权限信息的异常
    this(message, transactionId, false, false, false, null); // 调用完整构造函数，默认不设置任何权限相关标志
  }

  public TransactionException(String message, Throwable cause, @Nullable String transactionId) { // 构造函数：包含错误消息、异常原因和事务ID的版本，用于包装底层异常
    this(message, cause, transactionId, false, false, false, null); // 调用完整构造函数，默认不设置任何权限相关标志，保留异常链
  }

  public TransactionException( // 完整构造函数：允许自定义所有异常属性，包括消息、事务ID、各类权限错误标志和所需权限类型
      String message, // 错误描述消息，将被自动追加事务ID后缀以增强可追溯性
      @Nullable String transactionId, // 可选的事务ID，用于标识发生异常的具体事务
      boolean authenticationError, // 认证错误标志，true表示该异常源于身份认证失败
      boolean authorizationError, // 授权错误标志，true表示该异常源于权限不足
      boolean superuserRequired, // 超级用户要求标志，true表示该操作需要超级用户权限
      @Nullable AuthAdmin.Privilege requiredPrivilege) { // 执行操作所需的特定权限类型，可为空
    super(addTransactionIdToMessage(message, transactionId)); // 调用父类构造函数，将事务ID追加到消息中以便追踪
    this.transactionId = transactionId; // 保存事务ID到成员变量
    this.authenticationError = authenticationError; // 保存认证错误标志
    this.authorizationError = authorizationError; // 保存授权错误标志
    this.superuserRequired = superuserRequired; // 保存超级用户要求标志
    this.requiredPrivilege = requiredPrivilege; // 保存所需权限类型
  }

  public TransactionException( // 完整构造函数的重载版本：额外支持异常原因参数，用于包装底层异常并保留完整的异常链
      String message, // 错误描述消息，将被自动追加事务ID后缀
      Throwable cause, // 导致此异常的底层异常，用于构建异常链以便调试
      @Nullable String transactionId, // 可选的事务ID
      boolean authenticationError, // 认证错误标志
      boolean authorizationError, // 授权错误标志
      boolean superuserRequired, // 超级用户要求标志
      @Nullable AuthAdmin.Privilege requiredPrivilege) { // 所需权限类型
    super(addTransactionIdToMessage(message, transactionId), cause); // 调用父类构造函数，传入追加事务ID后的消息和异常原因
    this.transactionId = transactionId; // 保存事务ID
    this.authenticationError = authenticationError; // 保存认证错误标志
    this.authorizationError = authorizationError; // 保存授权错误标志
    this.superuserRequired = superuserRequired; // 保存超级用户要求标志
    this.requiredPrivilege = requiredPrivilege; // 保存所需权限类型
  }

  /**
   * Returns the transaction ID associated with the transaction that threw the exception.
   *
   * @return the transaction ID associated with the transaction that threw the exception
   */ // 获取关联的事务ID，返回Optional包装以安全处理可能为空的情况
  public Optional<String> getTransactionId() { // 获取抛出此异常的事务的ID，返回Optional包装以支持函数式编程风格
    return Optional.ofNullable(transactionId); // 将可能为null的事务ID包装为Optional对象
  }

  private static String addTransactionIdToMessage(String message, @Nullable String transactionId) { // 私有静态方法：将事务ID追加到错误消息末尾，避免重复追加
    if (transactionId == null) { // 如果事务ID为空，直接返回原始消息
      return message; // 不需要追加事务ID
    }

    String suffix = ". Transaction ID: " + transactionId; // 构建事务ID后缀字符串，格式为". Transaction ID: {id}"

    // To avoid a duplicated transaction ID, check if the message already has a transaction ID // 检查消息是否已包含事务ID后缀，避免重复追加
    if (!message.endsWith(suffix)) { // 如果消息不以事务ID后缀结尾，说明需要追加
      return message + suffix; // 将事务ID后缀追加到消息末尾
    } else { // 如果消息已包含事务ID后缀
      return message; // 直接返回原始消息，避免重复
    }
  }

  public boolean isAuthenticationError() { // 判断是否为认证错误
    return authenticationError; // 返回认证错误标志的值
  }

  public boolean isAuthorizationError() { // 判断是否为授权错误
    return authorizationError; // 返回授权错误标志的值
  }

  public boolean isSuperuserRequired() { // 判断是否需要超级用户权限
    return superuserRequired; // 返回超级用户要求标志的值
  }

  public Optional<AuthAdmin.Privilege> getRequiredPrivilege() { // 获取执行操作所需的权限类型
    return Optional.ofNullable(requiredPrivilege); // 将可能为null的权限类型包装为Optional对象
  }
}
