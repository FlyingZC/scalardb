package com.scalar.db.transaction.consensuscommit; // 定义 ConsensusCommitScanner 接口所在的包，该接口属于共识提交事务模块

import com.scalar.db.api.TransactionCrudOperable; // 导入 TransactionCrudOperable 接口，提供事务可操作的基础扫描器接口

public interface ConsensusCommitScanner extends TransactionCrudOperable.Scanner { // 定义共识提交扫描器接口，继承自事务可操作扫描器，用于在共识提交事务中提供扫描功能，支持检查扫描器是否已关闭
  boolean isClosed(); // 声明检查扫描器是否已关闭的方法，返回 true 表示扫描器已关闭，false 表示扫描器仍然打开
} // 接口定义结束
