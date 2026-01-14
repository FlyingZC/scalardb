package com.scalar.db.api;

/**
 * Represents information about a virtual table, which is a view created by joining two source
 * tables. // 表示虚拟表的信息，虚拟表是通过连接两个源表创建的视图
 */
public interface VirtualTableInfo { // 虚拟表信息接口，用于存储虚拟表的元数据信息，包括虚拟表本身及其左右两个源表的命名空间和表名，以及连接类型
  /**
   * Returns the namespace name of the virtual table. // 返回虚拟表的命名空间名称
   *
   * @return the namespace name of the virtual table // 返回虚拟表的命名空间名称
   */
  String getNamespaceName(); // 获取虚拟表的命名空间名称，用于标识虚拟表所属的逻辑命名空间

  /**
   * Returns the table name of the virtual table. // 返回虚拟表的表名
   *
   * @return the table name of the virtual table // 返回虚拟表的表名
   */
  String getTableName(); // 获取虚拟表的表名，用于唯一标识虚拟表

  /**
   * Returns the namespace name of the left source table. // 返回左源表的命名空间名称
   *
   * @return the namespace name of the left source table // 返回左源表的命名空间名称
   */
  String getLeftSourceNamespaceName(); // 获取左源表的命名空间名称，标识连接操作中左表所属的命名空间

  /**
   * Returns the table name of the left source table. // 返回左源表的表名
   *
   * @return the table name of the left source table // 返回左源表的表名
   */
  String getLeftSourceTableName(); // 获取左源表的表名，标识连接操作中左表的名称

  /**
   * Returns the namespace name of the right source table. // 返回右源表的命名空间名称
   *
   * @return the namespace name of the right source table // 返回右源表的命名空间名称
   */
  String getRightSourceNamespaceName(); // 获取右源表的命名空间名称，标识连接操作中右表所属的命名空间

  /**
   * Returns the table name of the right source table. // 返回右源表的表名
   *
   * @return the table name of the right source table // 返回右源表的表名
   */
  String getRightSourceTableName(); // 获取右源表的表名，标识连接操作中右表的名称

  /**
   * Returns the join type used to create this virtual table. // 返回用于创建此虚拟表的连接类型
   *
   * @return the join type (INNER or LEFT_OUTER) // 返回连接类型（INNER或LEFT_OUTER）
   */
  VirtualTableJoinType getJoinType(); // 获取连接类型，指定虚拟表是使用内连接（INNER）还是左外连接（LEFT_OUTER）创建的
}
