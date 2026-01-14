package com.scalar.db.storage.jdbc;

import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.concurrent.NotThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NotThreadSafe
public class ScannerImpl extends AbstractScanner { // JDBC存储实现的扫描器类，用于遍历JDBC查询结果集，继承自AbstractScanner抽象类，负责将JDBC ResultSet转换为ScalarDB的Result对象
  private static final Logger logger = LoggerFactory.getLogger(ScannerImpl.class); // 日志记录器，用于记录扫描器操作过程中的警告和错误信息

  private final ResultInterpreter resultInterpreter; // 结果解释器，负责将JDBC ResultSet的每一行转换为ScalarDB的Result对象，是数据转换的核心组件
  private final Connection connection; // JDBC数据库连接对象，用于与数据库建立连接并执行SQL语句
  private final PreparedStatement preparedStatement; // JDBC预处理语句对象，用于执行SQL查询并获取结果集
  private final ResultSet resultSet; // JDBC结果集对象，包含SQL查询返回的数据行，通过next()方法遍历
  private final boolean commitAndCloseConnectionOnClose; // 标志位，指示关闭扫描器时是否需要提交事务并关闭数据库连接

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public ScannerImpl( // 构造函数，初始化JDBC扫描器，接收结果解释器、数据库连接、预处理语句、结果集和关闭标志位
      ResultInterpreter resultInterpreter, // 结果解释器参数，用于将ResultSet转换为Result对象
      Connection connection, // 数据库连接参数，提供与数据库的连接通道
      PreparedStatement preparedStatement, // 预处理语句参数，包含已编译的SQL查询语句
      ResultSet resultSet, // 结果集参数，包含查询返回的数据
      boolean commitAndCloseConnectionOnClose) { // 关闭标志位参数，控制关闭时的资源清理行为
    this.resultInterpreter = Objects.requireNonNull(resultInterpreter); // 验证并赋值结果解释器，确保非空
    this.connection = Objects.requireNonNull(connection); // 验证并赋值数据库连接，确保非空
    this.preparedStatement = Objects.requireNonNull(preparedStatement); // 验证并赋值预处理语句，确保非空
    this.resultSet = Objects.requireNonNull(resultSet); // 验证并赋值结果集，确保非空
    this.commitAndCloseConnectionOnClose = commitAndCloseConnectionOnClose; // 赋值关闭标志位，决定close方法的行为
  }

  @Override
  public Optional<Result> one() throws ExecutionException { // 获取下一个结果的方法，返回Optional包装的Result对象，如果没有更多数据则返回Optional.empty()
    try { // 开始try块，捕获SQL执行过程中的异常
      if (resultSet.next()) { // 移动结果集游标到下一行，如果存在下一行数据则返回true
        return Optional.of(resultInterpreter.interpret(resultSet)); // 使用结果解释器将当前ResultSet行转换为Result对象，并用Optional包装返回
      } // 结束if块
      return Optional.empty(); // 如果结果集没有更多数据，返回空的Optional对象
    } catch (SQLException e) { // 捕获SQL异常，处理数据库访问错误
      throw new ExecutionException( // 抛出执行异常，包装SQL异常信息
          CoreError.JDBC_FETCHING_NEXT_RESULT_FAILED.buildMessage(e.getMessage()), e); // 使用核心错误构建器生成错误消息，包含原始异常
    } // 结束catch块
  } // 结束one方法

  @Override
  public List<Result> all() throws ExecutionException { // 获取所有剩余结果的方法，返回包含所有Result对象的列表
    try { // 开始try块，捕获SQL执行过程中的异常
      List<Result> ret = new ArrayList<>(); // 创建ArrayList用于存储所有查询结果
      while (resultSet.next()) { // 循环遍历结果集，直到没有更多数据行
        ret.add(resultInterpreter.interpret(resultSet)); // 将当前ResultSet行转换为Result对象并添加到结果列表中
      } // 结束while循环
      return ret; // 返回包含所有结果的结果列表
    } catch (SQLException e) { // 捕获SQL异常，处理数据库访问错误
      throw new ExecutionException( // 抛出执行异常，包装SQL异常信息
          CoreError.JDBC_FETCHING_NEXT_RESULT_FAILED.buildMessage(e.getMessage()), e); // 使用核心错误构建器生成错误消息，包含原始异常
    } // 结束catch块
  } // 结束all方法

  @Override
  public void close() throws IOException { // 关闭扫描器的方法，释放所有JDBC资源（ResultSet、PreparedStatement和Connection）
    try { // 开始try块，尝试关闭结果集
      resultSet.close(); // 关闭JDBC结果集，释放数据库游标资源
    } catch (SQLException e) { // 捕获关闭结果集时的SQL异常
      logger.warn("Failed to close the resultSet", e); // 记录警告日志，不中断关闭流程
    } // 结束catch块
    try { // 开始try块，尝试关闭预处理语句
      preparedStatement.close(); // 关闭JDBC预处理语句，释放语句资源
    } catch (SQLException e) { // 捕获关闭预处理语句时的SQL异常
      logger.warn("Failed to close the preparedStatement", e); // 记录警告日志，不中断关闭流程
    } // 结束catch块

    if (commitAndCloseConnectionOnClose) { // 检查是否需要在关闭时提交事务并关闭连接
      try { // 开始try块，尝试提交事务
        connection.commit(); // 提交当前事务，确认所有数据库变更
      } catch (SQLException e) { // 捕获提交事务时的SQL异常
        try { // 开始嵌套try块，尝试回滚事务
          connection.rollback(); // 回滚事务，撤销所有未提交的数据库变更
        } catch (SQLException ex) { // 捕获回滚事务时的SQL异常
          e.addSuppressed(ex); // 将回滚异常作为被抑制异常添加到提交异常中，保留完整错误信息
        } // 结束嵌套catch块

        throw new IOException( // 抛出IO异常，表示关闭扫描器失败
            CoreError.JDBC_CLOSING_SCANNER_FAILED.buildMessage(e.getMessage()), e); // 使用核心错误构建器生成错误消息，包含原始异常
      } finally { // finally块确保无论提交成功与否都执行
        try { // 开始try块，尝试关闭数据库连接
          connection.close(); // 关闭JDBC数据库连接，释放连接池资源
        } catch (SQLException e) { // 捕获关闭连接时的SQL异常
          logger.warn("Failed to close the connection", e); // 记录警告日志，不中断关闭流程
        } // 结束catch块
      } // 结束finally块
    } // 结束if块
  } // 结束close方法
} // 结束ScannerImpl类定义
