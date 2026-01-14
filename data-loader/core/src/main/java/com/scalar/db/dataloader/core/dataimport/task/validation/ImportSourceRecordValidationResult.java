package com.scalar.db.dataloader.core.dataimport.task.validation; // 定义包路径，该类位于数据导入任务的验证子包中

import java.util.ArrayList; // 导入ArrayList类，用于存储验证错误消息列表
import java.util.Collections; // 导入Collections工具类，用于创建不可修改的集合视图
import java.util.HashSet; // 导入HashSet类，用于存储包含错误的列名集合
import java.util.List; // 导入List接口，定义错误消息列表的类型
import java.util.Set; // 导入Set接口，定义错误列名集合的类型
import javax.annotation.concurrent.Immutable; // 导入Immutable注解，标记该类为不可变类以确保线程安全

/** The validation result for a data source record */ // 数据源记录的验证结果，用于封装导入数据源记录时的验证错误信息
@Immutable // 标记该类为不可变类，确保实例创建后其状态不会被修改，从而保证线程安全
public final class ImportSourceRecordValidationResult { // 定义最终的验证结果类，用于存储和返回数据源记录的验证结果，包含错误消息列表和错误列名集合

  private final List<String> errorMessages; // 存储所有验证错误消息的列表，记录数据导入过程中发现的具体错误描述
  private final Set<String> columnsWithErrors; // 存储包含错误的列名集合，用于快速判断哪些列存在验证错误

  /** Constructor */ // 构造函数，用于创建一个新的验证结果实例
  public ImportSourceRecordValidationResult() { // 默认构造函数，初始化空的错误消息列表和错误列名集合
    this.errorMessages = new ArrayList<>(); // 初始化错误消息列表为空的ArrayList，准备存储验证错误
    this.columnsWithErrors = new HashSet<>(); // 初始化错误列名集合为空的HashSet，准备存储存在错误的列名
  }

  /**
   * Add a validation error message for a column. Also marking the column as containing an error.
   *
   * @param columnName column name
   * @param errorMessage error message
   */ // 为指定列添加验证错误消息，并将该列标记为包含错误
  public void addErrorMessage(String columnName, String errorMessage) { // 添加错误消息的方法，接收列名和错误消息作为参数
    this.columnsWithErrors.add(columnName); // 将列名添加到错误列名集合中，标记该列存在验证错误
    this.errorMessages.add(errorMessage); // 将错误消息添加到错误消息列表中，记录具体的验证错误描述
  }

  /**
   * Return error messages list.
   *
   * @return Immutable list of validation error messages.
   */ // 返回错误消息列表，提供对验证错误消息的只读访问
  public List<String> getErrorMessages() { // 获取错误消息列表的方法
    return Collections.unmodifiableList(this.errorMessages); // 返回错误消息列表的不可修改视图，防止外部代码修改内部状态
  }

  /**
   * A set of columns with errors is stored and returned.
   *
   * @return Immutable set of columns that had errors.
   */ // 返回包含错误的列名集合，提供对错误列的只读访问
  public Set<String> getColumnsWithErrors() { // 获取错误列名集合的方法
    return Collections.unmodifiableSet(this.columnsWithErrors); // 返回错误列名集合的不可修改视图，防止外部代码修改内部状态
  }

  /**
   * Stores validation result.
   *
   * @return Validation is valid or not.
   */ // 判断验证结果是否有效，即是否存在任何验证错误
  public boolean isValid() { // 判断验证是否通过的方法
    return this.errorMessages.isEmpty(); // 通过检查错误消息列表是否为空来判断验证是否通过，空列表表示没有错误
  }
} // 类定义结束
