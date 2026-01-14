package com.scalar.db.api;

/**
 * The type of join to perform between two source tables of a virtual table. // 虚拟表的两个源表之间要执行的连接类型
 *
 * <p>This enum defines the types of joins that can be performed when creating a virtual table that // 此枚举定义了在创建一个组合两个源表数据的虚拟表时可以执行的连接类型
 * combines data from two source tables. // 该枚举用于指定虚拟表创建时如何连接两个源表的数据
 */
public enum VirtualTableJoinType { // 定义虚拟表连接类型的枚举，用于指定两个源表之间的连接方式
  /**
   * An inner join returns only the rows where there is a match in both source tables based on their // 内连接仅返回在两个源表中根据主键都有匹配的行
   * primary key. // 基于主键匹配，只返回两个源表中都存在的记录
   */
  INNER, // 内连接类型，只返回两个源表中都匹配的行

  /**
   * A left outer join returns all rows from the left source table and the matched rows from the // 左外连接返回左源表的所有行和右源表中匹配的行
   * right source table. If there is no match for a left row, the right-side columns appear as // 如果左表的某一行没有匹配，右侧列显示为NULL
   * {@code NULL}. // 对于左表中没有匹配的记录，右表对应的列值为NULL
   */
  LEFT_OUTER // 左外连接类型，返回左表所有行，右表匹配行，不匹配则为NULL
}
