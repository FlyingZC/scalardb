package com.scalar.db.common;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;

public abstract class DecoratedDistributedTransactionAdmin implements DistributedTransactionAdmin { // 分布式事务管理员的装饰器抽象类，采用装饰器模式包装DistributedTransactionAdmin接口，用于在不修改原有实现的基础上扩展功能，子类可以重写特定方法来添加自定义逻辑

  private final DistributedTransactionAdmin distributedTransactionAdmin; // 被装饰的分布式事务管理员实例，所有操作最终委托给该实例执行，使用final确保不可变，保证线程安全

  public DecoratedDistributedTransactionAdmin( // 构造函数，接收一个DistributedTransactionAdmin实例进行包装
      DistributedTransactionAdmin distributedTransactionAdmin) { // 参数：被装饰的分布式事务管理员实例
    this.distributedTransactionAdmin = distributedTransactionAdmin; // 将传入的实例赋值给成员变量，完成装饰器的初始化
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间，namespace为命名空间名称，options为可选配置参数，如副本因子、一致性级别等
      throws ExecutionException { // 抛出执行异常，表示操作过程中可能发生的错误
    distributedTransactionAdmin.createNamespace(namespace, options); // 委托给被包装的实例执行创建命名空间操作
  }

  @Override
  public void createNamespace(String namespace, boolean ifNotExists, Map<String, String> options) // 创建命名空间，ifNotExists为true时仅在命名空间不存在时创建，避免重复创建错误
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createNamespace(namespace, ifNotExists, options); // 委托给被包装的实例执行条件性创建命名空间操作
  }

  @Override
  public void createNamespace(String namespace, boolean ifNotExists) throws ExecutionException { // 创建命名空间，仅指定命名空间名称和ifNotExists标志，使用默认选项
    distributedTransactionAdmin.createNamespace(namespace, ifNotExists); // 委托给被包装的实例执行
  }

  @Override
  public void createNamespace(String namespace) throws ExecutionException { // 创建命名空间，最简形式，仅指定命名空间名称
    distributedTransactionAdmin.createNamespace(namespace); // 委托给被包装的实例执行
  }

  @Override
  public void createTable( // 创建表，指定表元数据和配置选项
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // namespace为命名空间，table为表名，metadata包含表结构定义（列名、数据类型、分区键等），options为可选配置
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createTable(namespace, table, metadata, options); // 委托给被包装的实例执行创建表操作
  }

  @Override
  public void createTable( // 创建表，支持条件性创建
      String namespace, // 命名空间名称
      String table, // 表名
      TableMetadata metadata, // 表元数据
      boolean ifNotExists, // 是否仅在表不存在时创建
      Map<String, String> options) // 可选配置参数
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createTable(namespace, table, metadata, ifNotExists, options); // 委托给被包装的实例执行条件性创建表操作
  }

  @Override
  public void createTable( // 创建表，不指定配置选项
      String namespace, String table, TableMetadata metadata, boolean ifNotExists) // 使用默认配置选项
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createTable(namespace, table, metadata, ifNotExists); // 委托给被包装的实例执行
  }

  @Override
  public void createTable(String namespace, String table, TableMetadata metadata) // 创建表，最简形式，仅指定命名空间、表名和元数据
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createTable(namespace, table, metadata); // 委托给被包装的实例执行
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表，namespace为命名空间，table为表名，如果表不存在会抛出异常
    distributedTransactionAdmin.dropTable(namespace, table); // 委托给被包装的实例执行删除表操作
  }

  @Override
  public void dropTable(String namespace, String table, boolean ifExists) // 删除表，ifExists为true时仅在表存在时删除，避免表不存在时的异常
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropTable(namespace, table, ifExists); // 委托给被包装的实例执行条件性删除表操作
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间，namespace为命名空间名称，如果命名空间不存在会抛出异常
    distributedTransactionAdmin.dropNamespace(namespace); // 委托给被包装的实例执行删除命名空间操作
  }

  @Override
  public void dropNamespace(String namespace, boolean ifExists) throws ExecutionException { // 删除命名空间，ifExists为true时仅在命名空间存在时删除
    distributedTransactionAdmin.dropNamespace(namespace, ifExists); // 委托给被包装的实例执行条件性删除命名空间操作
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据但保留表结构，namespace为命名空间，table为表名
    distributedTransactionAdmin.truncateTable(namespace, table); // 委托给被包装的实例执行清空表操作
  }

  @Override
  public void createIndex( // 创建索引，用于加速查询
      String namespace, String table, String columnName, Map<String, String> options) // namespace为命名空间，table为表名，columnName为要建索引的列名，options为可选配置
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createIndex(namespace, table, columnName, options); // 委托给被包装的实例执行创建索引操作
  }

  @Override
  public void createIndex( // 创建索引，支持条件性创建
      String namespace, // 命名空间
      String table, // 表名
      String columnName, // 列名
      boolean ifNotExists, // 是否仅在索引不存在时创建
      Map<String, String> options) // 可选配置
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createIndex(namespace, table, columnName, ifNotExists, options); // 委托给被包装的实例执行条件性创建索引操作
  }

  @Override
  public void createIndex(String namespace, String table, String columnName, boolean ifNotExists) // 创建索引，不指定配置选项
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createIndex(namespace, table, columnName, ifNotExists); // 委托给被包装的实例执行
  }

  @Override
  public void createIndex(String namespace, String table, String columnName) // 创建索引，最简形式
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createIndex(namespace, table, columnName); // 委托给被包装的实例执行
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引，namespace为命名空间，table为表名，columnName为索引列名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropIndex(namespace, table, columnName); // 委托给被包装的实例执行删除索引操作
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName, boolean ifExists) // 删除索引，ifExists为true时仅在索引存在时删除
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropIndex(namespace, table, columnName, ifExists); // 委托给被包装的实例执行条件性删除索引操作
  }

  @Override
  public boolean indexExists(String namespace, String table, String columnName) // 检查索引是否存在，namespace为命名空间，table为表名，columnName为索引列名
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.indexExists(namespace, table, columnName); // 委托给被包装的实例执行索引存在性检查，返回true表示索引存在
  }

  @Nullable
  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表的元数据信息，包含表结构定义，namespace为命名空间，table为表名，返回null表示表不存在
    return distributedTransactionAdmin.getTableMetadata(namespace, table); // 委托给被包装的实例执行获取表元数据操作
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取指定命名空间下的所有表名集合，namespace为命名空间名称
    return distributedTransactionAdmin.getNamespaceTableNames(namespace); // 委托给被包装的实例执行获取表名集合操作
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在，namespace为命名空间名称
    return distributedTransactionAdmin.namespaceExists(namespace); // 委托给被包装的实例执行命名空间存在性检查，返回true表示命名空间存在
  }

  @Override
  public boolean tableExists(String namespace, String table) throws ExecutionException { // 检查表是否存在，namespace为命名空间，table为表名
    return distributedTransactionAdmin.tableExists(namespace, table); // 委托给被包装的实例执行表存在性检查，返回true表示表存在
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间，用于在元数据不一致时进行修复，namespace为命名空间名称，options为修复选项
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.repairNamespace(namespace, options); // 委托给被包装的实例执行命名空间修复操作
  }

  @Override
  public void repairTable( // 修复表，用于在表元数据不一致时进行修复
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // namespace为命名空间，table为表名，metadata为期望的表元数据，options为修复选项
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.repairTable(namespace, table, metadata, options); // 委托给被包装的实例执行表修复操作
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列
      String namespace, String table, String columnName, DataType columnType) // namespace为命名空间，table为表名，columnName为新列名，columnType为新列的数据类型
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.addNewColumnToTable(namespace, table, columnName, columnType); // 委托给被包装的实例执行添加列操作
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列，支持加密选项
      String namespace, String table, String columnName, DataType columnType, boolean encrypted) // namespace为命名空间，table为表名，columnName为新列名，columnType为新列的数据类型，encrypted为true表示该列需要加密存储
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.addNewColumnToTable( // 委托给被包装的实例执行添加列操作
        namespace, table, columnName, columnType, encrypted); // 传递所有参数
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列，支持加密和条件性添加
      String namespace, // 命名空间
      String table, // 表名
      String columnName, // 新列名
      DataType columnType, // 新列的数据类型
      boolean encrypted, // 是否加密
      boolean ifNotExists) // 是否仅在列不存在时添加
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.addNewColumnToTable( // 委托给被包装的实例执行条件性添加列操作
        namespace, table, columnName, columnType, encrypted, ifNotExists); // 传递所有参数
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表中删除列，namespace为命名空间，table为表名，columnName为要删除的列名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropColumnFromTable(namespace, table, columnName); // 委托给被包装的实例执行删除列操作
  }

  @Override
  public void dropColumnFromTable( // 从表中删除列，支持条件性删除
      String namespace, String table, String columnName, boolean ifExists) // namespace为命名空间，table为表名，columnName为要删除的列名，ifExists为true时仅在列存在时删除
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropColumnFromTable(namespace, table, columnName, ifExists); // 委托给被包装的实例执行条件性删除列操作
  }

  @Override
  public void renameColumn( // 重命名表的列
      String namespace, String table, String oldColumnName, String newColumnName) // namespace为命名空间，table为表名，oldColumnName为原列名，newColumnName为新列名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.renameColumn(namespace, table, oldColumnName, newColumnName); // 委托给被包装的实例执行列重命名操作
  }

  @Override
  public void alterColumnType( // 修改列的数据类型
      String namespace, String table, String columnName, DataType newColumnType) // namespace为命名空间，table为表名，columnName为列名，newColumnType为新的数据类型
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.alterColumnType(namespace, table, columnName, newColumnType); // 委托给被包装的实例执行修改列类型操作
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表，namespace为命名空间，oldTableName为原表名，newTableName为新表名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.renameTable(namespace, oldTableName, newTableName); // 委托给被包装的实例执行表重命名操作
  }

  @Override
  public void importTable(String namespace, String table, Map<String, String> options) // 从外部存储导入表，namespace为命名空间，table为表名，options为导入选项（如源表位置、格式等）
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.importTable(namespace, table, options); // 委托给被包装的实例执行表导入操作
  }

  @Override
  public void importTable( // 从外部存储导入表，支持覆盖列类型
      String namespace, // 命名空间
      String table, // 表名
      Map<String, String> options, // 导入选项
      Map<String, DataType> overrideColumnsType) // 覆盖列类型的映射，key为列名，value为新的数据类型
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.importTable(namespace, table, options, overrideColumnsType); // 委托给被包装的实例执行带列类型覆盖的表导入操作
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间的名称集合
    return distributedTransactionAdmin.getNamespaceNames(); // 委托给被包装的实例执行获取命名空间名称集合操作
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级数据库或表结构，options为升级选项（如目标版本、迁移策略等）
    distributedTransactionAdmin.upgrade(options); // 委托给被包装的实例执行升级操作
  }

  @Override
  public void createCoordinatorTables(Map<String, String> options) throws ExecutionException { // 创建分布式事务协调器所需的表，用于存储事务状态和协调信息，options为创建选项
    distributedTransactionAdmin.createCoordinatorTables(options); // 委托给被包装的实例执行创建协调器表操作
  }

  @Override
  public void createCoordinatorTables(boolean ifNotExist, Map<String, String> options) // 创建协调器表，支持条件性创建，ifNotExist为true时仅在表不存在时创建
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createCoordinatorTables(ifNotExist, options); // 委托给被包装的实例执行条件性创建协调器表操作
  }

  @Override
  public void createCoordinatorTables(boolean ifNotExist) throws ExecutionException { // 创建协调器表，使用默认选项
    distributedTransactionAdmin.createCoordinatorTables(ifNotExist); // 委托给被包装的实例执行
  }

  @Override
  public void createCoordinatorTables() throws ExecutionException { // 创建协调器表，最简形式
    distributedTransactionAdmin.createCoordinatorTables(); // 委托给被包装的实例执行
  }

  @Override
  public void dropCoordinatorTables() throws ExecutionException { // 删除协调器表，如果表不存在会抛出异常
    distributedTransactionAdmin.dropCoordinatorTables(); // 委托给被包装的实例执行删除协调器表操作
  }

  @Override
  public void dropCoordinatorTables(boolean ifExist) throws ExecutionException { // 删除协调器表，ifExist为true时仅在表存在时删除
    distributedTransactionAdmin.dropCoordinatorTables(ifExist); // 委托给被包装的实例执行条件性删除协调器表操作
  }

  @Override
  public void truncateCoordinatorTables() throws ExecutionException { // 清空协调器表数据但保留表结构
    distributedTransactionAdmin.truncateCoordinatorTables(); // 委托给被包装的实例执行清空协调器表操作
  }

  @Override
  public boolean coordinatorTablesExist() throws ExecutionException { // 检查协调器表是否存在
    return distributedTransactionAdmin.coordinatorTablesExist(); // 委托给被包装的实例执行协调器表存在性检查，返回true表示协调器表存在
  }

  @Override
  public void repairCoordinatorTables(Map<String, String> options) throws ExecutionException { // 修复协调器表，用于在元数据不一致时进行修复，options为修复选项
    distributedTransactionAdmin.repairCoordinatorTables(options); // 委托给被包装的实例执行协调器表修复操作
  }

  @Override
  public void createUser(String username, @Nullable String password, UserOption... userOptions) // 创建用户，username为用户名，password为密码（可为null），userOptions为用户选项（如权限、角色等）
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createUser(username, password, userOptions); // 委托给被包装的实例执行创建用户操作
  }

  @Override
  public void alterUser(String username, @Nullable String password, UserOption... userOptions) // 修改用户信息，username为用户名，password为新密码（可为null表示不修改密码），userOptions为要修改的用户选项
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.alterUser(username, password, userOptions); // 委托给被包装的实例执行修改用户操作
  }

  @Override
  public void dropUser(String username) throws ExecutionException { // 删除用户，username为用户名
    distributedTransactionAdmin.dropUser(username); // 委托给被包装的实例执行删除用户操作
  }

  @Override
  public void grant( // 授予权限给用户
      String username, String namespaceName, String tableName, Privilege... privileges) // username为用户名，namespaceName为命名空间，tableName为表名，privileges为要授予的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grant(username, namespaceName, tableName, privileges); // 委托给被包装的实例执行授予表级权限操作
  }

  @Override
  public void grant(String username, String namespaceName, Privilege... privileges) // 授予权限给用户（命名空间级别），username为用户名，namespaceName为命名空间，privileges为要授予的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grant(username, namespaceName, privileges); // 委托给被包装的实例执行授予命名空间级权限操作
  }

  @Override
  public void revoke( // 撤销用户的权限
      String username, String namespaceName, String tableName, Privilege... privileges) // username为用户名，namespaceName为命名空间，tableName为表名，privileges为要撤销的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.revoke(username, namespaceName, tableName, privileges); // 委托给被包装的实例执行撤销表级权限操作
  }

  @Override
  public void revoke(String username, String namespaceName, Privilege... privileges) // 撤销用户的权限（命名空间级别），username为用户名，namespaceName为命名空间，privileges为要撤销的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.revoke(username, namespaceName, privileges); // 委托给被包装的实例执行撤销命名空间级权限操作
  }

  @Override
  public Optional<User> getUser(String username) throws ExecutionException { // 获取用户信息，username为用户名，返回Optional包装的User对象，不存在时返回Optional.empty()
    return distributedTransactionAdmin.getUser(username); // 委托给被包装的实例执行获取用户操作
  }

  @Override
  public List<User> getUsers() throws ExecutionException { // 获取所有用户列表
    return distributedTransactionAdmin.getUsers(); // 委托给被包装的实例执行获取用户列表操作
  }

  @Override
  public User getCurrentUser() throws ExecutionException { // 获取当前登录用户的信息
    return distributedTransactionAdmin.getCurrentUser(); // 委托给被包装的实例执行获取当前用户操作
  }

  @Override
  public Set<Privilege> getPrivileges(String username, String namespaceName) // 获取用户在指定命名空间下的权限集合，username为用户名，namespaceName为命名空间
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getPrivileges(username, namespaceName); // 委托给被包装的实例执行获取命名空间级权限操作
  }

  @Override
  public Set<Privilege> getPrivileges(String username, String namespaceName, String tableName) // 获取用户在指定表上的权限集合，username为用户名，namespaceName为命名空间，tableName为表名
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getPrivileges(username, namespaceName, tableName); // 委托给被包装的实例执行获取表级权限操作
  }

  @Override
  public void createRole(String roleName) throws ExecutionException { // 创建角色，roleName为角色名称，角色用于权限管理和用户分组
    distributedTransactionAdmin.createRole(roleName); // 委托给被包装的实例执行创建角色操作
  }

  @Override
  public void dropRole(String roleName) throws ExecutionException { // 删除角色，roleName为角色名称
    distributedTransactionAdmin.dropRole(roleName); // 委托给被包装的实例执行删除角色操作
  }

  @Override
  public List<Role> getRoles() throws ExecutionException { // 获取所有角色列表
    return distributedTransactionAdmin.getRoles(); // 委托给被包装的实例执行获取角色列表操作
  }

  @Override
  public List<RoleForUser> getRolesForUser(String username) throws ExecutionException { // 获取指定用户拥有的角色列表，username为用户名
    return distributedTransactionAdmin.getRolesForUser(username); // 委托给被包装的实例执行获取用户角色列表操作
  }

  @Override
  public void grantRoleToUser(String username, String roleName, boolean withAdminOption) // 将角色授予用户，username为用户名，roleName为角色名，withAdminOption为true表示用户可以将该角色授予其他用户
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grantRoleToUser(username, roleName, withAdminOption); // 委托给被包装的实例执行角色授予操作
  }

  @Override
  public void revokeRoleFromUser(String username, String roleName) throws ExecutionException { // 从用户撤销角色，username为用户名，roleName为角色名
    distributedTransactionAdmin.revokeRoleFromUser(username, roleName); // 委托给被包装的实例执行撤销用户角色操作
  }

  @Override
  public void revokeAdminOptionFromUser(String username, String roleName) // 撤销用户对角色的管理权限，username为用户名，roleName为角色名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.revokeAdminOptionFromUser(username, roleName); // 委托给被包装的实例执行撤销管理权限操作
  }

  @Override
  public List<GranteeUserRef> getGranteeUsersForRole(String roleName) throws ExecutionException { // 获取拥有指定角色的所有用户引用列表，roleName为角色名
    return distributedTransactionAdmin.getGranteeUsersForRole(roleName); // 委托给被包装的实例执行获取角色用户列表操作
  }

  @Override
  public void grantRoleToRole(String roleName, String memberRoleName, boolean withAdminOption) // 将角色授予另一个角色，实现角色继承，roleName为父角色，memberRoleName为成员角色，withAdminOption为true表示成员角色可以将父角色授予其他角色
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grantRoleToRole(roleName, memberRoleName, withAdminOption); // 委托给被包装的实例执行角色间授予操作
  }

  @Override
  public void revokeRoleFromRole(String roleName, String memberRoleName) throws ExecutionException { // 从角色撤销另一个角色，roleName为父角色，memberRoleName为成员角色
    distributedTransactionAdmin.revokeRoleFromRole(roleName, memberRoleName); // 委托给被包装的实例执行角色间撤销操作
  }

  @Override
  public void revokeAdminOptionFromRole(String roleName, String memberRoleName) // 撤销成员角色对父角色的管理权限，roleName为父角色，memberRoleName为成员角色
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.revokeAdminOptionFromRole(roleName, memberRoleName); // 委托给被包装的实例执行撤销角色管理权限操作
  }

  @Override
  public Set<Privilege> getRolePrivileges(String roleName, String namespaceName) // 获取角色在指定命名空间下的权限集合，roleName为角色名，namespaceName为命名空间
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getRolePrivileges(roleName, namespaceName); // 委托给被包装的实例执行获取角色命名空间级权限操作
  }

  @Override
  public Set<Privilege> getRolePrivileges(String roleName, String namespaceName, String tableName) // 获取角色在指定表上的权限集合，roleName为角色名，namespaceName为命名空间，tableName为表名
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getRolePrivileges(roleName, namespaceName, tableName); // 委托给被包装的实例执行获取角色表级权限操作
  }

  @Override
  public void grantPrivilegeToRole(String roleName, String namespaceName, Privilege... privileges) // 将权限授予角色（命名空间级别），roleName为角色名，namespaceName为命名空间，privileges为要授予的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grantPrivilegeToRole(roleName, namespaceName, privileges); // 委托给被包装的实例执行授予角色命名空间级权限操作
  }

  @Override
  public void grantPrivilegeToRole( // 将权限授予角色（表级别）
      String roleName, // 角色名
      String namespaceName, // 命名空间
      String tableName, // 表名
      Privilege... privileges) // 要授予的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.grantPrivilegeToRole( // 委托给被包装的实例执行授予角色表级权限操作
        roleName, namespaceName, tableName, privileges); // 传递所有参数
  }

  @Override
  public void revokePrivilegeFromRole( // 撤销角色的权限（命名空间级别）
      String roleName, String namespaceName, Privilege... privileges) throws ExecutionException { // roleName为角色名，namespaceName为命名空间，privileges为要撤销的权限列表
    distributedTransactionAdmin.revokePrivilegeFromRole(roleName, namespaceName, privileges); // 委托给被包装的实例执行撤销角色命名空间级权限操作
  }

  @Override
  public void revokePrivilegeFromRole( // 撤销角色的权限（表级别）
      String roleName, // 角色名
      String namespaceName, // 命名空间
      String tableName, // 表名
      Privilege... privileges) // 要撤销的权限列表
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.revokePrivilegeFromRole( // 委托给被包装的实例执行撤销角色表级权限操作
        roleName, namespaceName, tableName, privileges); // 传递所有参数
  }

  @Override
  public void createPolicy(String policyName, @Nullable String dataTagColumnName) // 创建ABAC（基于属性的访问控制）策略，policyName为策略名称，dataTagColumnName为用于存储数据标签的列名（可为null）
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createPolicy(policyName, dataTagColumnName); // 委托给被包装的实例执行创建策略操作
  }

  @Override
  public void enablePolicy(String policyName) throws ExecutionException { // 启用指定的ABAC策略，policyName为策略名称
    distributedTransactionAdmin.enablePolicy(policyName); // 委托给被包装的实例执行启用策略操作
  }

  @Override
  public void disablePolicy(String policyName) throws ExecutionException { // 禁用指定的ABAC策略，policyName为策略名称
    distributedTransactionAdmin.disablePolicy(policyName); // 委托给被包装的实例执行禁用策略操作
  }

  @Override
  public Optional<Policy> getPolicy(String policyName) throws ExecutionException { // 获取指定的ABAC策略信息，policyName为策略名称，返回Optional包装的Policy对象，不存在时返回Optional.empty()
    return distributedTransactionAdmin.getPolicy(policyName); // 委托给被包装的实例执行获取策略操作
  }

  @Override
  public List<Policy> getPolicies() throws ExecutionException { // 获取所有ABAC策略列表
    return distributedTransactionAdmin.getPolicies(); // 委托给被包装的实例执行获取策略列表操作
  }

  @Override
  public void createLevel( // 创建安全级别（用于ABAC），levelShortName为级别简称，levelLongName为级别全称，levelNumber为级别数值
      String policyName, String levelShortName, String levelLongName, int levelNumber) // policyName为所属策略名称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createLevel(policyName, levelShortName, levelLongName, levelNumber); // 委托给被包装的实例执行创建安全级别操作
  }

  @Override
  public void dropLevel(String policyName, String levelShortName) throws ExecutionException { // 删除安全级别，policyName为所属策略名称，levelShortName为级别简称
    distributedTransactionAdmin.dropLevel(policyName, levelShortName); // 委托给被包装的实例执行删除安全级别操作
  }

  @Override
  public Optional<Level> getLevel(String policyName, String levelShortName) // 获取指定的安全级别信息，policyName为所属策略名称，levelShortName为级别简称
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getLevel(policyName, levelShortName); // 委托给被包装的实例执行获取安全级别操作
  }

  @Override
  public List<Level> getLevels(String policyName) throws ExecutionException { // 获取指定策略下的所有安全级别列表，policyName为策略名称
    return distributedTransactionAdmin.getLevels(policyName); // 委托给被包装的实例执行获取安全级别列表操作
  }

  @Override
  public void createCompartment( // 创建安全区域（用于ABAC），compartmentShortName为区域简称，compartmentLongName为区域全称
      String policyName, String compartmentShortName, String compartmentLongName) // policyName为所属策略名称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createCompartment( // 委托给被包装的实例执行创建安全区域操作
        policyName, compartmentShortName, compartmentLongName); // 传递所有参数
  }

  @Override
  public void dropCompartment(String policyName, String compartmentShortName) // 删除安全区域，policyName为所属策略名称，compartmentShortName为区域简称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropCompartment(policyName, compartmentShortName); // 委托给被包装的实例执行删除安全区域操作
  }

  @Override
  public Optional<Compartment> getCompartment(String policyName, String compartmentShortName) // 获取指定的安全区域信息，policyName为所属策略名称，compartmentShortName为区域简称
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getCompartment(policyName, compartmentShortName); // 委托给被包装的实例执行获取安全区域操作
  }

  @Override
  public List<Compartment> getCompartments(String policyName) throws ExecutionException { // 获取指定策略下的所有安全区域列表，policyName为策略名称
    return distributedTransactionAdmin.getCompartments(policyName); // 委托给被包装的实例执行获取安全区域列表操作
  }

  @Override
  public void createGroup( // 创建用户组（用于ABAC），groupShortName为组简称，groupLongName为组全称，parentGroupShortName为父组简称（可为null表示无父组）
      String policyName,
      String groupShortName,
      String groupLongName,
      @Nullable String parentGroupShortName) // policyName为所属策略名称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createGroup( // 委托给被包装的实例执行创建用户组操作
        policyName, groupShortName, groupLongName, parentGroupShortName); // 传递所有参数
  }

  @Override
  public void dropGroup(String policyName, String groupShortName) throws ExecutionException { // 删除用户组，policyName为所属策略名称，groupShortName为组简称
    distributedTransactionAdmin.dropGroup(policyName, groupShortName); // 委托给被包装的实例执行删除用户组操作
  }

  @Override
  public Optional<Group> getGroup(String policyName, String groupShortName) // 获取指定的用户组信息，policyName为所属策略名称，groupShortName为组简称
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getGroup(policyName, groupShortName); // 委托给被包装的实例执行获取用户组操作
  }

  @Override
  public List<Group> getGroups(String policyName) throws ExecutionException { // 获取指定策略下的所有用户组列表，policyName为策略名称
    return distributedTransactionAdmin.getGroups(policyName); // 委托给被包装的实例执行获取用户组列表操作
  }

  @Override
  public void setLevelsToUser( // 为用户设置安全级别
      String policyName,
      String username,
      String levelShortName,
      @Nullable String defaultLevelShortName,
      @Nullable String rowLevelShortName) // policyName为策略名称，username为用户名，levelShortName为用户级别简称，defaultLevelShortName为默认级别简称（可为null），rowLevelShortName为行级别简称（可为null）
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.setLevelsToUser( // 委托给被包装的实例执行设置用户安全级别操作
        policyName, username, levelShortName, defaultLevelShortName, rowLevelShortName); // 传递所有参数
  }

  @Override
  public void addCompartmentToUser( // 为用户添加安全区域
      String policyName,
      String username,
      String compartmentShortName,
      AccessMode accessMode,
      boolean defaultCompartment,
      boolean rowCompartment) // policyName为策略名称，username为用户名，compartmentShortName为区域简称，accessMode为访问模式（读/写），defaultCompartment为true表示设置为默认区域，rowCompartment为true表示设置为行级区域
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.addCompartmentToUser( // 委托给被包装的实例执行添加用户安全区域操作
        policyName, username, compartmentShortName, accessMode, defaultCompartment, rowCompartment); // 传递所有参数
  }

  @Override
  public void removeCompartmentFromUser( // 从用户移除安全区域
      String policyName, String username, String compartmentShortName) // policyName为策略名称，username为用户名，compartmentShortName为区域简称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.removeCompartmentFromUser( // 委托给被包装的实例执行移除用户安全区域操作
        policyName, username, compartmentShortName); // 传递所有参数
  }

  @Override
  public void addGroupToUser( // 为用户添加用户组
      String policyName,
      String username,
      String groupShortName,
      AccessMode accessMode,
      boolean defaultGroup,
      boolean rowGroup) // policyName为策略名称，username为用户名，groupShortName为组简称，accessMode为访问模式（读/写），defaultGroup为true表示设置为默认组，rowGroup为true表示设置为行级组
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.addGroupToUser( // 委托给被包装的实例执行添加用户组操作
        policyName, username, groupShortName, accessMode, defaultGroup, rowGroup); // 传递所有参数
  }

  @Override
  public void removeGroupFromUser(String policyName, String username, String groupShortName) // 从用户移除用户组，policyName为策略名称，username为用户名，groupShortName为组简称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.removeGroupFromUser(policyName, username, groupShortName); // 委托给被包装的实例执行移除用户组操作
  }

  @Override
  public void dropUserTagInfoFromUser(String policyName, String username) // 删除用户的标签信息，policyName为策略名称，username为用户名
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.dropUserTagInfoFromUser(policyName, username); // 委托给被包装的实例执行删除用户标签信息操作
  }

  @Override
  public Optional<UserTagInfo> getUserTagInfo(String policyName, String username) // 获取用户的标签信息，policyName为策略名称，username为用户名，返回Optional包装的UserTagInfo对象
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getUserTagInfo(policyName, username); // 委托给被包装的实例执行获取用户标签信息操作
  }

  @Override
  public void createNamespacePolicy( // 创建命名空间级别的ABAC策略
      String namespacePolicyName, String policyName, String namespaceName) // namespacePolicyName为命名空间策略名称，policyName为关联的ABAC策略名称，namespaceName为命名空间名称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createNamespacePolicy( // 委托给被包装的实例执行创建命名空间策略操作
        namespacePolicyName, policyName, namespaceName); // 传递所有参数
  }

  @Override
  public void enableNamespacePolicy(String namespacePolicyName) throws ExecutionException { // 启用命名空间级别的ABAC策略，namespacePolicyName为命名空间策略名称
    distributedTransactionAdmin.enableNamespacePolicy(namespacePolicyName); // 委托给被包装的实例执行启用命名空间策略操作
  }

  @Override
  public void disableNamespacePolicy(String namespacePolicyName) throws ExecutionException { // 禁用命名空间级别的ABAC策略，namespacePolicyName为命名空间策略名称
    distributedTransactionAdmin.disableNamespacePolicy(namespacePolicyName); // 委托给被包装的实例执行禁用命名空间策略操作
  }

  @Override
  public Optional<NamespacePolicy> getNamespacePolicy(String namespacePolicyName) // 获取指定的命名空间级别ABAC策略信息，namespacePolicyName为命名空间策略名称
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getNamespacePolicy(namespacePolicyName); // 委托给被包装的实例执行获取命名空间策略操作
  }

  @Override
  public List<NamespacePolicy> getNamespacePolicies() throws ExecutionException { // 获取所有命名空间级别的ABAC策略列表
    return distributedTransactionAdmin.getNamespacePolicies(); // 委托给被包装的实例执行获取命名空间策略列表操作
  }

  @Override
  public void createTablePolicy( // 创建表级别的ABAC策略
      String tablePolicyName, String policyName, String namespaceName, String tableName) // tablePolicyName为表策略名称，policyName为关联的ABAC策略名称，namespaceName为命名空间名称，tableName为表名称
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createTablePolicy( // 委托给被包装的实例执行创建表策略操作
        tablePolicyName, policyName, namespaceName, tableName); // 传递所有参数
  }

  @Override
  public void enableTablePolicy(String tablePolicyName) throws ExecutionException { // 启用表级别的ABAC策略，tablePolicyName为表策略名称
    distributedTransactionAdmin.enableTablePolicy(tablePolicyName); // 委托给被包装的实例执行启用表策略操作
  }

  @Override
  public void disableTablePolicy(String tablePolicyName) throws ExecutionException { // 禁用表级别的ABAC策略，tablePolicyName为表策略名称
    distributedTransactionAdmin.disableTablePolicy(tablePolicyName); // 委托给被包装的实例执行禁用表策略操作
  }

  @Override
  public Optional<TablePolicy> getTablePolicy(String tablePolicyName) // 获取指定的表级别ABAC策略信息，tablePolicyName为表策略名称
      throws ExecutionException { // 抛出执行异常
    return distributedTransactionAdmin.getTablePolicy(tablePolicyName); // 委托给被包装的实例执行获取表策略操作
  }

  @Override
  public List<TablePolicy> getTablePolicies() throws ExecutionException { // 获取所有表级别的ABAC策略列表
    return distributedTransactionAdmin.getTablePolicies(); // 委托给被包装的实例执行获取表策略列表操作
  }

  @Override
  public void createReplicationTables(Map<String, String> options) throws ExecutionException { // 创建复制表，用于数据复制功能，options为创建选项
    distributedTransactionAdmin.createReplicationTables(options); // 委托给被包装的实例执行创建复制表操作
  }

  @Override
  public void createReplicationTables(boolean ifNotExist, Map<String, String> options) // 创建复制表，支持条件性创建，ifNotExist为true时仅在表不存在时创建
      throws ExecutionException { // 抛出执行异常
    distributedTransactionAdmin.createReplicationTables(ifNotExist, options); // 委托给被包装的实例执行条件性创建复制表操作
  }

  @Override
  public void createReplicationTables(boolean ifNotExist) throws ExecutionException { // 创建复制表，使用默认选项
    distributedTransactionAdmin.createReplicationTables(ifNotExist); // 委托给被包装的实例执行
  }

  @Override
  public void createReplicationTables() throws ExecutionException { // 创建复制表，最简形式
    distributedTransactionAdmin.createReplicationTables(); // 委托给被包装的实例执行
  }

  @Override
  public void dropReplicationTables() throws ExecutionException { // 删除复制表，如果表不存在会抛出异常
    distributedTransactionAdmin.dropReplicationTables(); // 委托给被包装的实例执行删除复制表操作
  }

  @Override
  public void dropReplicationTables(boolean ifExist) throws ExecutionException { // 删除复制表，ifExist为true时仅在表存在时删除
    distributedTransactionAdmin.dropReplicationTables(ifExist); // 委托给被包装的实例执行条件性删除复制表操作
  }

  @Override
  public void truncateReplicationTables() throws ExecutionException { // 清空复制表数据但保留表结构
    distributedTransactionAdmin.truncateReplicationTables(); // 委托给被包装的实例执行清空复制表操作
  }

  @Override
  public void repairReplicationTables(Map<String, String> options) throws ExecutionException { // 修复复制表，用于在元数据不一致时进行修复，options为修复选项
    distributedTransactionAdmin.repairReplicationTables(options); // 委托给被包装的实例执行复制表修复操作
  }

  @Override
  public boolean replicationTablesExist() throws ExecutionException { // 检查复制表是否存在
    return distributedTransactionAdmin.replicationTablesExist(); // 委托给被包装的实例执行复制表存在性检查，返回true表示复制表存在
  }

  @Override
  public void close() { // 关闭管理员，释放资源
    distributedTransactionAdmin.close(); // 委托给被包装的实例执行关闭操作
  }
}