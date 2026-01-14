package com.scalar.db.exception.storage;

import com.scalar.db.api.AuthAdmin;
import java.util.Optional;
import javax.annotation.Nullable;

public class ExecutionException extends Exception { // 表示存储执行过程中发生的异常，用于封装认证、授权等权限相关的错误信息

  private final boolean authenticationError; // 标识是否为认证错误，即用户身份验证失败
  private final boolean authorizationError; // 标识是否为授权错误，即用户已认证但权限不足
  private final boolean superuserRequired; // 标识是否需要超级用户权限才能执行该操作
  @Nullable private final AuthAdmin.Privilege requiredPrivilege; // 执行该操作所需的特定权限类型，可为null表示无特定权限要求

  public ExecutionException(String message) { // 构造函数：仅使用错误消息创建异常，默认所有权限标志为false
    this(message, false, false, false, null); // 调用完整构造函数，设置默认权限参数
  }

  public ExecutionException(String message, Throwable cause) { // 构造函数：使用错误消息和异常原因创建异常，默认所有权限标志为false
    this(message, cause, false, false, false, null); // 调用带cause的完整构造函数，设置默认权限参数
  }

  public ExecutionException(
      String message,
      boolean authenticationError,
      boolean authorizationError,
      boolean superuserRequired,
      @Nullable AuthAdmin.Privilege requiredPrivilege) { // 完整构造函数：使用消息和所有权限相关标志创建异常
    super(message); // 调用父类Exception的构造函数设置错误消息
    this.authenticationError = authenticationError; // 初始化认证错误标志
    this.authorizationError = authorizationError; // 初始化授权错误标志
    this.superuserRequired = superuserRequired; // 初始化超级用户需求标志
    this.requiredPrivilege = requiredPrivilege; // 初始化所需权限类型
  }

  public ExecutionException(
      String message,
      Throwable cause,
      boolean authenticationError,
      boolean authorizationError,
      boolean superuserRequired,
      @Nullable AuthAdmin.Privilege requiredPrivilege) { // 完整构造函数：使用消息、异常原因和所有权限相关标志创建异常
    super(message, cause); // 调用父类Exception的构造函数设置错误消息和根本原因
    this.authenticationError = authenticationError; // 初始化认证错误标志
    this.authorizationError = authorizationError; // 初始化授权错误标志
    this.superuserRequired = superuserRequired; // 初始化超级用户需求标志
    this.requiredPrivilege = requiredPrivilege; // 初始化所需权限类型
  }

  public boolean isAuthenticationError() { // 判断该异常是否由认证错误引起
    return authenticationError; // 返回认证错误标志的值
  }

  public boolean isAuthorizationError() { // 判断该异常是否由授权错误引起
    return authorizationError; // 返回授权错误标志的值
  }

  public boolean isSuperuserRequired() { // 判断该异常是否需要超级用户权限
    return superuserRequired; // 返回超级用户需求标志的值
  }

  public Optional<AuthAdmin.Privilege> getRequiredPrivilege() { // 获取执行操作所需的权限类型，以Optional包装确保空安全
    return Optional.ofNullable(requiredPrivilege); // 将可能为null的权限类型转换为Optional返回
  }
}
