package com.scalar.db.api; // 定义认证和授权管理接口所在的包

import com.scalar.db.common.CoreError; // 导入核心错误类，用于构建错误消息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理操作失败情况
import java.util.List; // 导入List集合接口，用于返回用户和角色列表
import java.util.Optional; // 导入Optional类，用于可能为空的返回值包装
import java.util.Set; // 导入Set集合接口，用于返回权限集合
import javax.annotation.Nullable; // 导入可空注解，用于标记可能为null的参数

/**
 * An interface for administrative operations for authentication and authorization. This interface // 认证和授权管理操作的接口，用于处理用户创建、删除以及权限授予和撤销等管理功能
 * is used for creating and dropping users, and granting and revoking privileges. // 该接口主要用于用户管理（创建和删除用户）以及权限管理（授予和撤销权限）
 */
public interface AuthAdmin { // 认证和授权管理接口，定义了ScalarDB框架中用户认证和授权相关的所有管理操作

  /**
   * Creates a user with the given username, password and user options. If the password is null, the // 使用给定的用户名、密码和用户选项创建用户，如果密码为null则创建无密码用户
   * user is created without a password. // 当密码为null时，创建的用户将不设置密码
   *
   * @param username the username // 要创建的用户名
   * @param password the password. If null, the user is created without a password // 用户密码，如果为null则创建无密码用户
   * @param userOptions the user options // 用户选项，用于指定用户属性（如是否为超级用户）
   * @throws IllegalArgumentException if the user already exists // 如果用户已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createUser(String username, @Nullable String password, UserOption... userOptions) // 创建用户方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Alters a user with the given username, password and user options. If the password is null, the // 修改用户信息，包括密码和用户选项，如果密码为null则不修改密码，如果为空则删除密码
   * password is not changed. If empty, the password is deleted. // 密码为null时保持原密码不变，为空字符串时删除密码
   *
   * @param username the username // 要修改的用户名
   * @param password the password. If null, the password is not changed. If empty, the password is // 用户密码，null表示不修改，空字符串表示删除密码
   *     deleted // 删除密码
   * @param userOptions the user options // 用户选项，用于更新用户属性
   * @throws IllegalArgumentException if the user does not exist // 如果用户不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void alterUser(String username, @Nullable String password, UserOption... userOptions) // 修改用户方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Drops a user with the given username. // 删除指定用户名的用户
   *
   * @param username the username // 要删除的用户名
   * @throws IllegalArgumentException if the user does not exist // 如果用户不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropUser(String username) throws ExecutionException { // 删除用户方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants privileges to a user for the given table. // 为指定用户授予对特定表的权限
   *
   * @param username the username // 要授予权限的用户名
   * @param namespaceName the namespace name of the table // 表所在的命名空间名称
   * @param tableName the table name // 表名称
   * @param privileges the privileges // 要授予的权限列表
   * @throws IllegalArgumentException if the user does not exist or the table does not exist // 如果用户或表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grant( // 授予表权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      String username, String namespaceName, String tableName, Privilege... privileges) // 参数包括用户名、命名空间名、表名和权限列表
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants privileges to a user for all tables in the given namespace. // 为指定用户授予对指定命名空间下所有表的权限
   *
   * @param username the username // 要授予权限的用户名
   * @param namespaceName the namespace name // 命名空间名称
   * @param privileges the privileges // 要授予的权限列表
   * @throws IllegalArgumentException if the user does not exist or the namespace does not exist // 如果用户或命名空间不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grant(String username, String namespaceName, Privilege... privileges) // 授予命名空间权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes privileges from a user for the given table. // 撤销指定用户对特定表的权限
   *
   * @param username the username // 要撤销权限的用户名
   * @param namespaceName the namespace name of the table // 表所在的命名空间名称
   * @param tableName the table name // 表名称
   * @param privileges the privileges // 要撤销的权限列表
   * @throws IllegalArgumentException if the user does not exist or the table does not exist // 如果用户或表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revoke( // 撤销表权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      String username, String namespaceName, String tableName, Privilege... privileges) // 参数包括用户名、命名空间名、表名和权限列表
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes privileges from a user for all tables in the given namespace. // 撤销指定用户对指定命名空间下所有表的权限
   *
   * @param username the username // 要撤销权限的用户名
   * @param namespaceName the namespace name // 命名空间名称
   * @param privileges the privileges // 要撤销的权限列表
   * @throws IllegalArgumentException if the user does not exist or the namespace does not exist // 如果用户或命名空间不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revoke(String username, String namespaceName, Privilege... privileges) // 撤销命名空间权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves a {@link User} for the given username. // 获取指定用户名的用户信息
   *
   * @param username the username // 要查询的用户名
   * @return a {@link User} for the given username // 返回指定用户名的User对象
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<User> getUser(String username) throws ExecutionException { // 获取用户方法，返回Optional包装的User对象，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves a list of {@link User}s. // 获取所有用户的列表
   *
   * @return a list of {@link User}s // 返回用户列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<User> getUsers() throws ExecutionException { // 获取所有用户方法，返回用户列表，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves the current logged-in user. // 获取当前登录的用户信息
   *
   * @return the current logged-in user // 返回当前登录的用户对象
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default User getCurrentUser() throws ExecutionException { // 获取当前用户方法，返回User对象，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves privileges for the given table for the given user. // 获取指定用户对特定表的权限
   *
   * @param username the username // 要查询的用户名
   * @param namespaceName the namespace name of the table // 表所在的命名空间名称
   * @param tableName the table name // 表名称
   * @return a set of privileges // 返回权限集合
   * @throws IllegalArgumentException if the user does not exist or the table does not exist // 如果用户或表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Set<Privilege> getPrivileges(String username, String namespaceName, String tableName) // 获取表权限方法，返回权限集合，默认实现抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves privileges for all tables in the given namespace for the given user. // 获取指定用户对指定命名空间下所有表的权限
   *
   * @param username the username // 要查询的用户名
   * @param namespaceName the namespace name // 命名空间名称
   * @return a set of privileges // 返回权限集合
   * @throws IllegalArgumentException if the user does not exist or the namespace does not exist // 如果用户或命名空间不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Set<Privilege> getPrivileges(String username, String namespaceName) // 获取命名空间权限方法，返回权限集合，默认实现抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Creates a role with the given role name. // 创建指定名称的角色
   *
   * @param roleName the role name // 要创建的角色名称
   * @throws IllegalArgumentException if the role already exists // 如果角色已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createRole(String roleName) throws ExecutionException { // 创建角色方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Drops a role with the given role name. // 删除指定名称的角色
   *
   * @param roleName the role name // 要删除的角色名称
   * @throws IllegalArgumentException if the role does not exist // 如果角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropRole(String roleName) throws ExecutionException { // 删除角色方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves a list of {@link Role}s. // 获取所有角色的列表
   *
   * @return a list of {@link Role}s // 返回角色列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<Role> getRoles() throws ExecutionException { // 获取所有角色方法，返回角色列表，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves a list of {@link RoleForUser}s for the given user. // 获取指定用户拥有的所有角色列表
   *
   * @param username the username // 要查询的用户名
   * @return a list of {@link RoleForUser}s for the given user // 返回指定用户的角色列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<RoleForUser> getRolesForUser(String username) throws ExecutionException { // 获取用户角色方法，返回角色列表，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants a role to a user. // 将角色授予给用户
   *
   * @param username the username // 要授予角色的用户名
   * @param roleName the role name // 要授予的角色名称
   * @param withAdminOption if true, the user can grant the role to other users or roles // 如果为true，用户可以将该角色授予其他用户或角色
   * @throws IllegalArgumentException if the user does not exist or the role does not exist // 如果用户或角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grantRoleToUser(String username, String roleName, boolean withAdminOption) // 授予角色给用户方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes a role from a user. // 从用户撤销角色
   *
   * @param username the username // 要撤销角色的用户名
   * @param roleName the role name // 要撤销的角色名称
   * @throws IllegalArgumentException if the user does not exist or the role does not exist // 如果用户或角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokeRoleFromUser(String username, String roleName) throws ExecutionException { // 从用户撤销角色方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes admin option from a user for a role. // 撤销用户对某个角色的管理员选项
   *
   * @param username the username // 要撤销管理员选项的用户名
   * @param roleName the role name // 角色名称
   * @throws IllegalArgumentException if the user does not exist or the role does not exist // 如果用户或角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokeAdminOptionFromUser(String username, String roleName) // 撤销用户管理员选项方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves a list of {@link GranteeUserRef}s for the given role. // 获取指定角色授予的所有用户引用列表
   *
   * @param roleName the role name // 要查询的角色名称
   * @return a list of {@link GranteeUserRef}s for the given role // 返回该角色授予的用户引用列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<GranteeUserRef> getGranteeUsersForRole(String roleName) throws ExecutionException { // 获取角色用户方法，返回用户引用列表，默认实现抛出不支持操作异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants a member role to a role. Users or roles that have the role will inherit all privileges // 将成员角色授予给角色，拥有该角色的用户或角色将继承成员角色的所有权限
   * from the member role. // 实现角色层次结构，支持权限的继承机制
   *
   * @param roleName the role name // 要授予成员角色的角色名称
   * @param memberRoleName the member role name to be granted to the role // 要授予的成员角色名称
   * @param withAdminOption if true, users or roles that have the role can grant the member role to // 如果为true，拥有该角色的用户或角色可以将成员角色授予其他用户或角色
   *     other users or roles // 实现权限传递
   * @throws IllegalArgumentException if the role does not exist or the member role does not exist // 如果角色或成员角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grantRoleToRole(String roleName, String memberRoleName, boolean withAdminOption) // 授予角色给角色方法，建立角色层次结构，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes a role from another role. // 从角色撤销另一个角色
   *
   * @param roleName the role name // 要撤销成员角色的角色名称
   * @param memberRoleName the member role name // 要撤销的成员角色名称
   * @throws IllegalArgumentException if the role does not exist or the member role does not exist // 如果角色或成员角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokeRoleFromRole(String roleName, String memberRoleName) // 从角色撤销角色方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes admin option from a role for another role. // 撤销角色对另一个角色的管理员选项
   *
   * @param roleName the role name // 要撤销管理员选项的角色名称
   * @param memberRoleName the member role name // 成员角色名称
   * @throws IllegalArgumentException if the role does not exist or the member role does not exist // 如果角色或成员角色不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokeAdminOptionFromRole(String roleName, String memberRoleName) // 撤销角色管理员选项方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves privileges for the given role and namespace. // 获取指定角色在指定命名空间下的权限
   *
   * @param roleName the role name // 要查询的角色名称
   * @param namespaceName the namespace name // 命名空间名称
   * @return a set of privileges for the given role and namespace // 返回角色在命名空间下的权限集合
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Set<Privilege> getRolePrivileges(String roleName, String namespaceName) // 获取角色命名空间权限方法，返回权限集合，默认实现抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Retrieves privileges for the given role, namespace, and table. // 获取指定角色在指定命名空间和表下的权限
   *
   * @param roleName the role name // 要查询的角色名称
   * @param namespaceName the namespace name // 命名空间名称
   * @param tableName the table name // 表名称
   * @return a set of privileges for the given role, namespace, and table // 返回角色在表上的权限集合
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Set<Privilege> getRolePrivileges(String roleName, String namespaceName, String tableName) // 获取角色表权限方法，返回权限集合，默认实现抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants privileges to a role for all tables in the given namespace. // 为指定角色授予对指定命名空间下所有表的权限
   *
   * @param roleName the role name // 要授予权限的角色名称
   * @param namespaceName the namespace name // 命名空间名称
   * @param privileges the privileges // 要授予的权限列表
   * @throws IllegalArgumentException if the role does not exist or the namespace does not exist // 如果角色或命名空间不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grantPrivilegeToRole(String roleName, String namespaceName, Privilege... privileges) // 授予角色命名空间权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Grants privileges to a role for the given table. // 为指定角色授予对特定表的权限
   *
   * @param roleName the role name // 要授予权限的角色名称
   * @param namespaceName the namespace name of the table // 表所在的命名空间名称
   * @param tableName the table name // 表名称
   * @param privileges the privileges // 要授予的权限列表
   * @throws IllegalArgumentException if the role does not exist or the table does not exist // 如果角色或表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void grantPrivilegeToRole( // 授予角色表权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      String roleName, String namespaceName, String tableName, Privilege... privileges) // 参数包括角色名、命名空间名、表名和权限列表
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes privileges from a role for all tables in the given namespace. // 撤销指定角色对指定命名空间下所有表的权限
   *
   * @param roleName the role name // 要撤销权限的角色名称
   * @param namespaceName the namespace name // 命名空间名称
   * @param privileges the privileges // 要撤销的权限列表
   * @throws IllegalArgumentException if the role does not exist or the namespace does not exist // 如果角色或命名空间不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokePrivilegeFromRole( // 撤销角色命名空间权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      String roleName, String namespaceName, Privilege... privileges) throws ExecutionException { // 参数包括角色名、命名空间名和权限列表，声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /**
   * Revokes privileges from a role for the given table. // 撤销指定角色对特定表的权限
   *
   * @param roleName the role name // 要撤销权限的角色名称
   * @param namespaceName the namespace name of the table // 表所在的命名空间名称
   * @param tableName the table name // 表名称
   * @param privileges the privileges // 要撤销的权限列表
   * @throws IllegalArgumentException if the role does not exist or the table does not exist // 如果角色或表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void revokePrivilegeFromRole( // 撤销角色表权限方法，默认实现抛出不支持操作异常，要求子类实现具体逻辑
      String roleName, String namespaceName, String tableName, Privilege... privileges) // 参数包括角色名、命名空间名、表名和权限列表
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.AUTH_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示认证功能未启用
  }

  /** Represents a user. */ // 用户接口，表示ScalarDB中的用户实体
  interface User { // 用户接口，定义了用户的基本属性和行为
    /**
     * Returns the username. // 获取用户名
     *
     * @return the username // 返回用户名字符串
     */
    String getName(); // 获取用户名方法，返回用户名称

    /**
     * Returns whether the user is a superuser. // 判断用户是否为超级用户
     *
     * @return whether the user is a superuser // 返回true表示是超级用户，false表示普通用户
     */
    boolean isSuperuser(); // 判断是否为超级用户方法，超级用户拥有所有权限
  }

  /** Represents a role, including its granted roles. */ // 角色接口，表示ScalarDB中的角色实体，包括其被授予的角色
  interface Role { // 角色接口，定义了角色的基本属性和行为
    /**
     * Returns the role name. // 获取角色名称
     *
     * @return the role name // 返回角色名字符串
     */
    String getName(); // 获取角色名方法，返回角色名称

    /**
     * Returns the roles granted to the role. // 获取授予给该角色的所有角色列表
     *
     * @return the roles granted to the role // 返回被授予的角色引用列表
     */
    List<GrantedRoleRef> getGrantedRoles(); // 获取被授予角色方法，返回列表用于构建角色层次结构
  }

  /**
   * Represents a role granted to a specific user, including whether the user has admin option for // 表示授予给特定用户的角色，包括用户是否对该角色拥有管理员选项
   * this role. // 管理员选项允许用户将角色授予其他用户
   */
  interface RoleForUser extends Role { // 用户角色接口，继承Role接口，专门表示授予给用户的角色
    /**
     * Returns whether the user has admin option for this role. This is distinct from the admin // 判断用户是否对该角色拥有管理员选项，这与角色层次结构中的管理员选项不同
     * option in role hierarchies, which applies to role-to-role grants. // 角色层次结构中的管理员选项适用于角色之间的授予
     *
     * @return whether the user has admin option for this role // 返回true表示用户有管理员选项，可以授予角色给其他用户
     */
    boolean hasAdminOptionOnUser(); // 判断用户是否有管理员选项方法
  }

  /** A reference to a grantee user of a role. */ // 角色被授予用户引用接口，表示被授予角色的用户引用
  interface GranteeUserRef { // 被授予用户引用接口，定义了被授予用户的基本信息
    /**
     * Returns the username. // 获取用户名
     *
     * @return the username // 返回用户名字符串
     */
    String getName(); // 获取用户名方法，返回被授予角色的用户名称

    /**
     * Returns whether admin option is granted for this assignment. // 判断该角色授予是否包含管理员选项
     *
     * @return whether admin option is granted for this assignment // 返回true表示授予时包含管理员选项
     */
    boolean hasAdminOption(); // 判断是否有管理员选项方法
  }

  /** A reference to a granted role. */ // 被授予角色引用接口，表示被授予的角色引用
  interface GrantedRoleRef { // 被授予角色引用接口，定义了被授予角色的基本信息
    /**
     * Returns the granted role name. // 获取被授予的角色名称
     *
     * @return the granted role name // 返回被授予的角色名字符串
     */
    String getName(); // 获取角色名方法，返回被授予的角色名称

    /**
     * Returns whether admin option is granted for this role grant. // 判断该角色授予是否包含管理员选项
     *
     * @return whether admin option is granted for this role grant // 返回true表示授予时包含管理员选项
     */
    boolean hasAdminOption(); // 判断是否有管理员选项方法
  }

  /** The user options. */ // 用户选项枚举，定义了创建用户时可用的选项
  enum UserOption { // 用户选项枚举类型
    /** If specified, the user is created as a superuser. */ // 超级用户选项，指定时创建的用户为超级用户
    SUPERUSER, // 超级用户选项，拥有所有权限

    /**
     * If specified, the user is created as a non-superuser. If neither SUPERUSER nor NO_SUPERUSER // 非超级用户选项，指定时创建的用户为普通用户，如果既不指定SUPERUSER也不指定NO_SUPERUSER则默认为普通用户
     * is specified, the user is created as a non-superuser. // 默认创建普通用户
     */
    NO_SUPERUSER, // 非超级用户选项，明确指定创建普通用户
  }

  /** The privileges for ScalarDB operations. */ // 权限枚举，定义了ScalarDB操作的各种权限类型
  enum Privilege { // 权限枚举类型
    /** The privilege for read (Get and Scan) operations. */ // 读权限，允许执行Get和Scan操作
    READ, // 读权限，用于查询数据

    /** The privilege for write (Put, Insert, Upsert, and Update) operations. */ // 写权限，允许执行Put、Insert、Upsert和Update操作
    WRITE, // 写权限，用于插入和更新数据

    /** The privilege for delete (Delete) operations. */ // 删除权限，允许执行Delete操作
    DELETE, // 删除权限，用于删除数据

    /** The privilege for creating tables and indexes. */ // 创建权限，允许创建表和索引
    CREATE, // 创建权限，用于创建数据库对象

    /** The privilege for dropping tables and indexes. */ // 删除权限，允许删除表和索引
    DROP, // 删除权限，用于删除数据库对象

    /** The privilege for truncating tables. */ // 清空权限，允许清空表数据
    TRUNCATE, // 清空权限，用于清空表数据但保留表结构

    /** The privilege for altering tables. */ // 修改权限，允许修改表结构
    ALTER, // 修改权限，用于修改表结构

    /** The privilege for granting and revoking privileges on tables to other users. */ // 授权权限，允许授予和撤销其他用户的表权限
    GRANT // 授权权限，用于权限管理
  }
}