package com.scalar.db.api; // 定义包名，该接口位于ScalarDB框架的API层

import com.scalar.db.common.CoreError; // 导入核心错误类，用于构建ABAC未启用时的错误消息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，所有方法都可能抛出此异常
import java.util.List; // 导入Java集合框架的List接口，用于返回多个策略、级别、区间、组等
import java.util.Optional; // 导入Optional类，用于可能为空的返回值，避免空指针异常
import javax.annotation.Nullable; // 导入Nullable注解，标记参数可以为null

/** An interface for administrative operations for attribute-based access control. */ // 这是一个用于基于属性访问控制（ABAC）管理操作的接口，定义了ABAC系统的所有管理功能
public interface AbacAdmin { // AbacAdmin接口，提供ABAC策略、级别、区间、组、用户标签、命名空间策略和表策略的完整管理能力

  /**
   * Creates a policy with the given name and data tag column name.
   * 创建一个具有给定名称和数据标签列名的策略
   *
   * @param policyName the policy name // 策略名称，用于唯一标识一个ABAC策略
   * @param dataTagColumnName the data tag column name. If null, the default data tag column name is // 数据标签列名，如果为null则使用默认的数据标签列名
   *     used // 默认值
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createPolicy(String policyName, @Nullable String dataTagColumnName) // 创建策略方法，使用default关键字提供默认实现，若ABAC未启用则抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Enables a policy that has the given name.
   * 启用具有给定名称的策略
   *
   * @param policyName the policy name // 要启用的策略名称
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void enablePolicy(String policyName) throws ExecutionException { // 启用策略方法，使指定策略生效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Disables a policy that has the given name.
   * 禁用具有给定名称的策略
   *
   * @param policyName the policy name // 要禁用的策略名称
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void disablePolicy(String policyName) throws ExecutionException { // 禁用策略方法，使指定策略失效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a policy that has the given name.
   * 检索具有给定名称的策略
   *
   * @param policyName the policy name // 要检索的策略名称
   * @return the policy // 返回策略对象，如果策略不存在则返回空的Optional
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<Policy> getPolicy(String policyName) throws ExecutionException { // 获取策略方法，通过策略名称查询策略
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all policies.
   * 检索所有策略
   *
   * @return the policies // 返回所有策略的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<Policy> getPolicies() throws ExecutionException { // 获取所有策略方法，返回系统中定义的所有ABAC策略
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Creates a level with the given short name, long name and level number for the given policy.
   * 为给定策略创建具有给定短名称、长名称和级别编号的级别
   *
   * @param policyName the policy name // 策略名称，指定级别所属的策略
   * @param levelShortName the short name of the level // 级别的短名称，用于标识和引用
   * @param levelLongName the long name of the level // 级别的长名称，用于显示和描述
   * @param levelNumber the level number // 级别编号，用于定义级别的层级顺序
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createLevel( // 创建级别方法，在指定策略下定义一个新的访问级别
      String policyName, String levelShortName, String levelLongName, int levelNumber) // 参数包括策略名称、级别短名、级别长名和级别编号
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Drops a level that has the given short name for the given policy.
   * 删除给定策略中具有给定短名称的级别
   *
   * @param policyName the policy name // 策略名称，指定要删除的级别所属的策略
   * @param levelShortName the short name of the level // 级别的短名称，标识要删除的级别
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropLevel(String policyName, String levelShortName) throws ExecutionException { // 删除级别方法，从指定策略中移除一个级别
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a level that has the given short name for the given policy.
   * 检索给定策略中具有给定短名称的级别
   *
   * @param policyName the policy name // 策略名称，指定要查询的级别所属的策略
   * @param levelShortName the short name of the level // 级别的短名称，标识要查询的级别
   * @return the level // 返回级别对象，如果级别不存在则返回空的Optional
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<Level> getLevel(String policyName, String levelShortName) // 获取级别方法，通过策略名称和级别短名查询级别
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all levels for the given policy.
   * 检索给定策略的所有级别
   *
   * @param policyName the policy name // 策略名称，指定要查询的策略
   * @return the levels // 返回该策略下所有级别的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<Level> getLevels(String policyName) throws ExecutionException { // 获取所有级别方法，返回指定策略下定义的所有访问级别
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Creates a compartment with the given short name and long name for the given policy.
   * 为给定策略创建具有给定短名称和长名称的区间（隔离域）
   *
   * @param policyName the policy name // 策略名称，指定区间所属的策略
   * @param compartmentShortName the short name of the compartment // 区间的短名称，用于标识和引用
   * @param compartmentLongName the long name of the compartment // 区间的长名称，用于显示和描述
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createCompartment( // 创建区间方法，在指定策略下定义一个新的访问区间，用于数据隔离
      String policyName, String compartmentShortName, String compartmentLongName) // 参数包括策略名称、区间短名和区间长名
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Drops a compartment that has the given short name for the given policy.
   * 删除给定策略中具有给定短名称的区间
   *
   * @param policyName the policy name // 策略名称，指定要删除的区间所属的策略
   * @param compartmentShortName the short name of the compartment // 区间的短名称，标识要删除的区间
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropCompartment(String policyName, String compartmentShortName) // 删除区间方法，从指定策略中移除一个区间
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a compartment that has the given short name for the given policy.
   * 检索给定策略中具有给定短名称的区间
   *
   * @param policyName the policy name // 策略名称，指定要查询的区间所属的策略
   * @param compartmentShortName the short name of the compartment // 区间的短名称，标识要查询的区间
   * @return the compartment // 返回区间对象，如果区间不存在则返回空的Optional
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<Compartment> getCompartment(String policyName, String compartmentShortName) // 获取区间方法，通过策略名称和区间短名查询区间
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all compartments for the given policy.
   * 检索给定策略的所有区间
   *
   * @param policyName the policy name // 策略名称，指定要查询的策略
   * @return the compartments // 返回该策略下所有区间的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<Compartment> getCompartments(String policyName) throws ExecutionException { // 获取所有区间方法，返回指定策略下定义的所有访问区间
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Creates a group with the given short name, long name, and the short name of the parent group
   * for the given policy.
   * 为给定策略创建具有给定短名称、长名称和父组短名称的组
   *
   * @param policyName the policy name // 策略名称，指定组所属的策略
   * @param groupShortName the short name of the group // 组的短名称，用于标识和引用
   * @param groupLongName the long name of the group // 组的长名称，用于显示和描述
   * @param parentGroupShortName the short name of the parent group. If null, the group is a // 父组的短名称，如果为null则该组为顶级组
   *     top-level group // 表示该组没有父组
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createGroup( // 创建组方法，在指定策略下定义一个新的访问组，支持层级结构
      String policyName,
      String groupShortName,
      String groupLongName,
      @Nullable String parentGroupShortName) // 参数包括策略名称、组短名、组长名和父组短名（可为null）
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Drops a group that has the given short name for the given policy.
   * 删除给定策略中具有给定短名称的组
   *
   * @param policyName the policy name // 策略名称，指定要删除的组所属的策略
   * @param groupShortName the short name of the group // 组的短名称，标识要删除的组
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropGroup(String policyName, String groupShortName) throws ExecutionException { // 删除组方法，从指定策略中移除一个组
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a group that has the given short name for the given policy.
   * 检索给定策略中具有给定短名称的组
   *
   * @param policyName the policy name // 策略名称，指定要查询的组所属的策略
   * @param groupShortName the short name of the group // 组的短名称，标识要查询的组
   * @return the group // 返回组对象，如果组不存在则返回空的Optional
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<Group> getGroup(String policyName, String groupShortName) // 获取组方法，通过策略名称和组短名查询组
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all groups for the given policy.
   * 检索给定策略的所有组
   *
   * @param policyName the policy name // 策略名称，指定要查询的策略
   * @return the groups // 返回该策略下所有组的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<Group> getGroups(String policyName) throws ExecutionException { // 获取所有组方法，返回指定策略下定义的所有访问组
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Sets the given levels of the given policy to a user that has the given username.
   * 为具有给定用户名的用户设置给定策略的指定级别
   *
   * @param policyName the policy name // 策略名称，指定要设置的级别所属的策略
   * @param username the username // 用户名，标识要设置级别的用户
   * @param levelShortName the short name of the level to set // 要设置的级别的短名称
   * @param defaultLevelShortName the short name of the default level. If null, the {@code // 默认级别的短名称，如果为null则使用levelShortName作为默认级别
   *     levelShortName} will be used as the default level // 表示未指定默认级别时使用主级别
   * @param rowLevelShortName the short name of the row level. If null, the {@code // 行级别的短名称，如果为null则使用defaultLevelShortName作为行级别
   *     defaultLevelShortName} will be used as the row level // 表示未指定行级别时使用默认级别
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void setLevelsToUser( // 为用户设置级别方法，定义用户在不同场景下的访问级别
      String policyName,
      String username,
      String levelShortName,
      @Nullable String defaultLevelShortName,
      @Nullable String rowLevelShortName) // 参数包括策略名称、用户名、级别短名、默认级别短名和行级别短名（后两者可为null）
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Adds the given compartment of the given policy to a user that has the given username. Before
   * adding the compartment, levels must be set to the user.
   * 为具有给定用户名的用户添加给定策略的指定区间，添加区间前必须先为用户设置级别
   *
   * @param policyName the policy name // 策略名称，指定要添加的区间所属的策略
   * @param username the username // 用户名，标识要添加区间的用户
   * @param compartmentShortName the short name of the compartment // 区间的短名称，标识要添加的区间
   * @param accessMode the access mode // 访问模式，定义用户对该区间的访问权限类型（只读或读写）
   * @param defaultCompartment whether the compartment is a default compartment // 是否为默认区间，默认区间用于未明确指定时的默认访问
   * @param rowCompartment whether the compartment is a row compartment // 是否为行区间，行区间用于行级访问控制
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void addCompartmentToUser( // 为用户添加区间方法，授予用户对特定区间的访问权限
      String policyName,
      String username,
      String compartmentShortName,
      AccessMode accessMode,
      boolean defaultCompartment,
      boolean rowCompartment) // 参数包括策略名称、用户名、区间短名、访问模式、是否默认区间、是否行区间
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Removes the given compartment of the given policy from a user that has the given username.
   * 从具有给定用户名的用户中移除给定策略的指定区间
   *
   * @param policyName the policy name // 策略名称，指定要移除的区间所属的策略
   * @param username the username // 用户名，标识要移除区间的用户
   * @param compartmentShortName the short name of the compartment // 区间的短名称，标识要移除的区间
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void removeCompartmentFromUser( // 从用户移除区间方法，撤销用户对特定区间的访问权限
      String policyName, String username, String compartmentShortName) throws ExecutionException { // 参数包括策略名称、用户名和区间短名
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Adds the given group of the given policy to a user that has the given username. Before adding
   * the group, levels must be set to the user.
   * 为具有给定用户名的用户添加给定策略的指定组，添加组前必须先为用户设置级别
   *
   * @param policyName the policy name // 策略名称，指定要添加的组所属的策略
   * @param username the username // 用户名，标识要添加组的用户
   * @param groupShortName the short name of the group // 组的短名称，标识要添加的组
   * @param accessMode the access mode // 访问模式，定义用户对该组的访问权限类型（只读或读写）
   * @param defaultGroup whether the group is a default group // 是否为默认组，默认组用于未明确指定时的默认访问
   * @param rowGroup whether the group is a row group // 是否为行组，行组用于行级访问控制
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void addGroupToUser( // 为用户添加组方法，授予用户对特定组的访问权限，通过组继承组的所有权限
      String policyName,
      String username,
      String groupShortName,
      AccessMode accessMode,
      boolean defaultGroup,
      boolean rowGroup) // 参数包括策略名称、用户名、组短名、访问模式、是否默认组、是否行组
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Removes the given group of the given policy from a user that has the given username.
   * 从具有给定用户名的用户中移除给定策略的指定组
   *
   * @param policyName the policy name // 策略名称，指定要移除的组所属的策略
   * @param username the username // 用户名，标识要移除组的用户
   * @param groupShortName the short name of the group // 组的短名称，标识要移除的组
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void removeGroupFromUser(String policyName, String username, String groupShortName) // 从用户移除组方法，撤销用户对特定组的访问权限
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Drops the user tag information of a user with the given username for the given policy.
   * 删除具有给定用户名的用户在给定策略中的用户标签信息
   *
   * @param policyName the policy name // 策略名称，指定用户标签信息所属的策略
   * @param username the username // 用户名，标识要删除标签信息的用户
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void dropUserTagInfoFromUser(String policyName, String username) // 删除用户标签信息方法，清除用户在指定策略下的所有ABAC配置
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves the user tag information of a user with the given username for the given policy.
   * 检索具有给定用户名的用户在给定策略中的用户标签信息
   *
   * @param policyName the policy name // 策略名称，指定用户标签信息所属的策略
   * @param username the username // 用户名，标识要查询标签信息的用户
   * @return the user tag information. If the user tag information is not registered, returns an // 返回用户标签信息，如果用户标签信息未注册则返回空的Optional
   *     empty optional // 表示该用户在该策略下没有配置任何ABAC属性
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<UserTagInfo> getUserTagInfo(String policyName, String username) // 获取用户标签信息方法，查询用户在指定策略下的完整ABAC配置
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Creates a namespace policy with the given policy and the given namespace.
   * 使用给定策略和给定命名空间创建命名空间策略
   *
   * @param namespacePolicyName the namespace policy name // 命名空间策略名称，用于唯一标识一个命名空间策略
   * @param policyName the policy name // 策略名称，指定要应用的ABAC策略
   * @param namespaceName the namespace name // 命名空间名称，指定要应用策略的命名空间
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createNamespacePolicy( // 创建命名空间策略方法，将ABAC策略应用到整个命名空间
      String namespacePolicyName, String policyName, String namespaceName) // 参数包括命名空间策略名称、策略名称和命名空间名称
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Enables a namespace policy that has the given name.
   * 启用具有给定名称的命名空间策略
   *
   * @param namespacePolicyName the namespace policy name // 命名空间策略名称，标识要启用的命名空间策略
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void enableNamespacePolicy(String namespacePolicyName) throws ExecutionException { // 启用命名空间策略方法，使指定命名空间策略生效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Disables a namespace policy that has the given name.
   * 禁用具有给定名称的命名空间策略
   *
   * @param namespacePolicyName the namespace policy name // 命名空间策略名称，标识要禁用的命名空间策略
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void disableNamespacePolicy(String namespacePolicyName) throws ExecutionException { // 禁用命名空间策略方法，使指定命名空间策略失效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a namespace policy that has the given name.
   * 检索具有给定名称的命名空间策略
   *
   * @param namespacePolicyName the namespace policy name // 命名空间策略名称，标识要查询的命名空间策略
   * @return the namespace policy. If the policy is not applied to the namespace, returns an empty // 返回命名空间策略对象，如果策略未应用到命名空间则返回空的Optional
   *     optional // 表示该命名空间没有应用任何ABAC策略
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<NamespacePolicy> getNamespacePolicy(String namespacePolicyName) // 获取命名空间策略方法，通过命名空间策略名称查询策略
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all namespace policies.
   * 检索所有命名空间策略
   *
   * @return the namespaces policies // 返回所有命名空间策略的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<NamespacePolicy> getNamespacePolicies() throws ExecutionException { // 获取所有命名空间策略方法，返回系统中定义的所有命名空间策略
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Creates a table policy with the given policy and the given table.
   * 使用给定策略和给定表创建表策略
   *
   * @param tablePolicyName the table policy name // 表策略名称，用于唯一标识一个表策略
   * @param policyName the policy name // 策略名称，指定要应用的ABAC策略
   * @param namespaceName the namespace name // 命名空间名称，指定表所在的命名空间
   * @param tableName the table name // 表名称，指定要应用策略的表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void createTablePolicy( // 创建表策略方法，将ABAC策略应用到特定的表
      String tablePolicyName, String policyName, String namespaceName, String tableName) // 参数包括表策略名称、策略名称、命名空间名称和表名称
      throws ExecutionException { // 声明可能抛出执行异常
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Enables a table policy that has the given name.
   * 启用具有给定名称的表策略
   *
   * @param tablePolicyName the table policy name // 表策略名称，标识要启用的表策略
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void enableTablePolicy(String tablePolicyName) throws ExecutionException { // 启用表策略方法，使指定表策略生效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Disables a table policy that has the given name.
   * 禁用具有给定名称的表策略
   *
   * @param tablePolicyName the table policy name // 表策略名称，标识要禁用的表策略
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default void disableTablePolicy(String tablePolicyName) throws ExecutionException { // 禁用表策略方法，使指定表策略失效
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves a table policy that has the given name.
   * 检索具有给定名称的表策略
   *
   * @param tablePolicyName the table policy name // 表策略名称，标识要查询的表策略
   * @return the table policy. If the policy is not applied to the table, returns an empty optional // 返回表策略对象，如果策略未应用到表则返回空的Optional
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default Optional<TablePolicy> getTablePolicy(String tablePolicyName) throws ExecutionException { // 获取表策略方法，通过表策略名称查询策略
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /**
   * Retrieves all table policies.
   * 检索所有表策略
   *
   * @return the table policies // 返回所有表策略的列表
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  default List<TablePolicy> getTablePolicies() throws ExecutionException { // 获取所有表策略方法，返回系统中定义的所有表策略
    throw new UnsupportedOperationException(CoreError.ABAC_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示ABAC功能未启用
  }

  /** The state of a policy. */ // 策略状态枚举，定义策略的启用和禁用状态
  enum PolicyState { // PolicyState枚举类，表示ABAC策略的当前状态
    /** The policy is enabled. */ // 策略已启用，表示该策略正在生效并应用于访问控制
    ENABLED, // 启用状态枚举值

    /** The policy is disabled. */ // 策略已禁用，表示该策略未生效，不应用于访问控制
    DISABLED // 禁用状态枚举值
  }

  /** The access mode for compartments and groups. */ // 访问模式枚举，定义区间和组的访问权限类型
  enum AccessMode { // AccessMode枚举类，表示用户对区间或组的访问权限级别
    /** The access mode for read only. */ // 只读访问模式，表示用户只能读取数据，不能修改
    READ_ONLY, // 只读模式枚举值

    /** The access mode for read and write. */ // 读写访问模式，表示用户可以读取和修改数据
    READ_WRITE // 读写模式枚举值
  }

  /** A policy for ABAC. All components of ABAC are associated with a policy. */ // ABAC策略接口，ABAC的所有组件都与策略关联，策略是ABAC系统的核心组织单元
  interface Policy { // Policy接口，定义ABAC策略的基本属性和访问方法
    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回策略的唯一标识名称
     */
    String getName(); // 获取策略名称方法，返回策略的唯一标识

    /**
     * Returns the data tag column name.
     * 返回数据标签列名
     *
     * @return the data tag column name // 返回用于存储数据标签的列名
     */
    String getDataTagColumnName(); // 获取数据标签列名方法，返回存储数据标签的数据库列名

    /**
     * Returns the state of the policy.
     * 返回策略状态
     *
     * @return the state // 返回策略的当前状态（启用或禁用）
     */
    PolicyState getState(); // 获取策略状态方法，返回策略的启用或禁用状态
  }

  /** A level that is one of the components of a tag in ABAC. */ // 级别接口，级别是ABAC标签的组件之一，用于定义访问的层级级别
  interface Level { // Level接口，定义ABAC访问级别的基本属性和访问方法
    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回级别所属的策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回该级别所属的ABAC策略名称

    /**
     * Returns the short name of the level.
     * 返回级别的短名称
     *
     * @return the short name of the level // 返回级别的短标识名称
     */
    String getShortName(); // 获取级别短名方法，返回级别的短标识符

    /**
     * Returns the long name of the level.
     * 返回级别的长名称
     *
     * @return the long name of the level // 返回级别的完整描述名称
     */
    String getLongName(); // 获取级别长名方法，返回级别的完整描述性名称

    /**
     * Returns the level number.
     * 返回级别编号
     *
     * @return the level number // 返回级别的层级编号，用于定义级别的顺序
     */
    int getLevelNumber(); // 获取级别编号方法，返回级别的层级顺序编号
  }

  /** A compartment that is one of the components of a tag in ABAC. */ // 区间接口，区间是ABAC标签的组件之一，用于数据隔离和访问控制
  interface Compartment { // Compartment接口，定义ABAC区间的基本属性和访问方法
    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回区间所属的策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回该区间所属的ABAC策略名称

    /**
     * Returns the short name of the compartment.
     * 返回区间的短名称
     *
     * @return the short name of the compartment // 返回区间的短标识名称
     */
    String getShortName(); // 获取区间短名方法，返回区间的短标识符

    /**
     * Returns the long name of the compartment.
     * 返回区间的长名称
     *
     * @return the long name of the compartment // 返回区间的完整描述名称
     */
    String getLongName(); // 获取区间长名方法，返回区间的完整描述性名称
  }

  /** A group that is one of the components of a tag in ABAC. */ // 组接口，组是ABAC标签的组件之一，用于组织用户和继承权限
  interface Group { // Group接口，定义ABAC组的基本属性和访问方法
    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回组所属的策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回该组所属的ABAC策略名称

    /**
     * Returns the short name of the group.
     * 返回组的短名称
     *
     * @return the short name of the group // 返回组的短标识名称
     */
    String getShortName(); // 获取组短名方法，返回组的短标识符

    /**
     * Returns the long name of the group.
     * 返回组的长名称
     *
     * @return the long name // 返回组的完整描述名称
     */
    String getLongName(); // 获取组长名方法，返回组的完整描述性名称

    /**
     * Returns the parent group short name if the group is not a top-level group.
     * 如果组不是顶级组，则返回父组的短名称
     *
     * @return the parent group short name. If the group is a top-level group, returns an empty // 返回父组的短名称，如果组是顶级组则返回空的Optional
     *     optional // 表示该组没有父组
     */
    Optional<String> getParentGroupShortName(); // 获取父组短名方法，返回父组的短标识符（如果存在）
  }

  /** The user tag information of a user for a policy in ABAC. */ // 用户标签信息接口，表示用户在ABAC策略中的完整标签配置，包含级别、区间和组信息
  interface UserTagInfo { // UserTagInfo接口，定义用户在ABAC策略中的完整访问控制配置

    /** The level information. */ // 级别信息接口，定义用户的级别相关配置
    interface LevelInfo { // LevelInfo接口，封装用户的级别设置信息
      /**
       * Returns the short name of the level.
       * 返回级别的短名称
       *
       * @return the short name of the level // 返回用户的主要级别短名称
       */
      String getLevelShortName(); // 获取级别短名方法，返回用户的主要级别标识

      /**
       * Returns the short name of the default level.
       * 返回默认级别的短名称
       *
       * @return the short name of the default level // 返回用户的默认级别短名称
       */
      String getDefaultLevelShortName(); // 获取默认级别短名方法，返回用户的默认级别标识

      /**
       * Returns the short name of the row level.
       * 返回行级别的短名称
       *
       * @return the short name of the row level // 返回用户的行级别短名称
       */
      String getRowLevelShortName(); // 获取行级别短名方法，返回用户的行级访问级别标识
    }

    /** The compartment information. */ // 区间信息接口，定义用户的区间相关配置
    interface CompartmentInfo { // CompartmentInfo接口，封装用户的区间访问权限信息
      /**
       * Returns the short names of the compartments that the user has read access to.
       * 返回用户具有读取访问权限的区间的短名称列表
       *
       * @return the short names of the compartments that the user has read access to // 返回用户可读的区间短名称列表
       */
      List<String> getReadCompartmentShortNames(); // 获取可读区间短名列表方法，返回用户具有读取权限的所有区间

      /**
       * Returns the short names of the compartments that the user has write access to.
       * 返回用户具有写入访问权限的区间的短名称列表
       *
       * @return the short names of the compartments that the user has write access to // 返回用户可写的区间短名称列表
       */
      List<String> getWriteCompartmentShortNames(); // 获取可写区间短名列表方法，返回用户具有写入权限的所有区间

      /**
       * Returns the short names of the default compartments that the user has read access to.
       * 返回用户具有读取访问权限的默认区间的短名称列表
       *
       * @return the short names of the default compartments that the user has read access to // 返回用户可读的默认区间短名称列表
       */
      List<String> getDefaultReadCompartmentShortNames(); // 获取默认可读区间短名列表方法，返回用户默认可读的区间

      /**
       * Returns the short names of the default compartments that the user has write access to.
       * 返回用户具有写入访问权限的默认区间的短名称列表
       *
       * @return the short names of // 返回用户可写的默认区间短名称列表
       */
      List<String> getDefaultWriteCompartmentShortNames(); // 获取默认可写区间短名列表方法，返回用户默认可写的区间

      /**
       * Returns the short names of the row compartments.
       * 返回行区间的短名称列表
       *
       * @return the short names of the row compartments // 返回用户的行级访问区间短名称列表
       */
      List<String> getRowCompartmentShortNames(); // 获取行区间短名列表方法，返回用户用于行级访问控制的区间
    }

    /** The group information. */ // 组信息接口，定义用户的组相关配置
    interface GroupInfo { // GroupInfo接口，封装用户的组访问权限信息
      /**
       * Returns the short names of the groups that the user has read access to.
       * 返回用户具有读取访问权限的组的短名称列表
       *
       * @return the short names of the groups that the user has read access to // 返回用户可读的组短名称列表
       */
      List<String> getReadGroupShortNames(); // 获取可读组短名列表方法，返回用户具有读取权限的所有组

      /**
       * Returns the short names of the groups that the user has write access to.
       * 返回用户具有写入访问权限的组的短名称列表
       *
       * @return the short names of the groups that the user has write access to // 返回用户可写的组短名称列表
       */
      List<String> getWriteGroupShortNames(); // 获取可写组短名列表方法，返回用户具有写入权限的所有组

      /**
       * Returns the short names of the default groups that the user has read access to.
       * 返回用户具有读取访问权限的默认组的短名称列表
       *
       * @return the short names of the default groups that the user has read access to // 返回用户可读的默认组短名称列表
       */
      List<String> getDefaultReadGroupShortNames(); // 获取默认可读组短名列表方法，返回用户默认可读的组

      /**
       * Returns the short names of the default groups that the user has write access to.
       * 返回用户具有写入访问权限的默认组的短名称列表
       *
       * @return the short names of the default groups that the user has write access to // 返回用户可写的默认组短名称列表
       */
      List<String> getDefaultWriteGroupShortNames(); // 获取默认可写组短名列表方法，返回用户默认可写的组

      /**
       * Returns the short names of the row groups.
       * 返回行组的短名称列表
       *
       * @return the short names of the row groups. // 返回用户的行级访问组短名称列表
       */
      List<String> getRowGroupShortNames(); // 获取行组短名列表方法，返回用户用于行级访问控制的组
    }

    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回用户标签信息所属的策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回该用户标签信息所属的ABAC策略名称

    /**
     * Returns the username.
     * 返回用户名
     *
     * @return the username // 返回用户名
     */
    String getUsername(); // 获取用户名方法，返回该用户标签信息所属的用户名

    /**
     * Returns the level information.
     * 返回级别信息
     *
     * @return the level information // 返回用户的级别信息对象
     */
    LevelInfo getLevelInfo(); // 获取级别信息方法，返回用户的级别配置信息

    /**
     * Returns the compartment information.
     * 返回区间信息
     *
     * @return the compartment information // 返回用户的区间信息对象
     */
    CompartmentInfo getCompartmentInfo(); // 获取区间信息方法，返回用户的区间访问权限信息

    /**
     * Returns the group information.
     * 返回组信息
     *
     * @return the group information // 返回用户的组信息对象
     */
    GroupInfo getGroupInfo(); // 获取组信息方法，返回用户的组访问权限信息
  }

  /** The namespace policy. */ // 命名空间策略接口，表示将ABAC策略应用到命名空间的配置
  interface NamespacePolicy { // NamespacePolicy接口，定义命名空间级别的ABAC策略应用配置
    /**
     * Returns the namespace policy name.
     * 返回命名空间策略名称
     *
     * @return the namespace policy name // 返回命名空间策略的唯一标识名称
     */
    String getName(); // 获取命名空间策略名称方法，返回命名空间策略的唯一标识

    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回应用的ABAC策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回应用到该命名空间的ABAC策略名称

    /**
     * Returns the namespace name.
     * 返回命名空间名称
     *
     * @return the namespace name // 返回命名空间名称
     */
    String getNamespaceName(); // 获取命名空间名称方法，返回应用策略的命名空间名称

    /**
     * Returns the state of the policy.
     * 返回策略状态
     *
     * @return the state of the policy // 返回策略的当前状态（启用或禁用）
     */
    PolicyState getState(); // 获取策略状态方法，返回命名空间策略的启用或禁用状态
  }

  /** The table policy. */ // 表策略接口，表示将ABAC策略应用到特定表的配置
  interface TablePolicy { // TablePolicy接口，定义表级别的ABAC策略应用配置
    /**
     * Returns the table policy name.
     * 返回表策略名称
     *
     * @return the table policy name // 返回表策略的唯一标识名称
     */
    String getName(); // 获取表策略名称方法，返回表策略的唯一标识

    /**
     * Returns the policy name.
     * 返回策略名称
     *
     * @return the policy name // 返回应用的ABAC策略名称
     */
    String getPolicyName(); // 获取策略名称方法，返回应用到该表的ABAC策略名称

    /**
     * Returns the namespace name.
     * 返回命名空间名称
     *
     * @return the namespace name // 返回表所在的命名空间名称
     */
    String getNamespaceName(); // 获取命名空间名称方法，返回表所在的命名空间名称

    /**
     * Returns the table name.
     * 返回表名称
     *
     * @return the table name // 返回表名称
     */
    String getTableName(); // 获取表名称方法，返回应用策略的表名称

    /**
     * Returns the state of the policy.
     * 返回策略状态
     *
     * @return the state of the policy // 返回策略的当前状态（启用或禁用）
     */
    PolicyState getState(); // 获取策略状态方法，返回表策略的启用或禁用状态
  }
}