# SQLite 専用化移行計画

## 1. 目的
本コネクタを MySQL 専用実装から SQLite 専用実装へ切り替える。

## 2. 方針
- クラス名・実装名は MySQL 由来から SQLite 由来へ置換する。
- サポート対象ドライバは sqlite のみとする。
- `database` は SQLite のローカルファイルパスのみ許可する（例: `/tmp/app.db`）。
- `hostname` / `port` / `username` / `password` は互換性のため設定項目として残すが、SQLite 専用モードでは未使用とする。

## 3. 実装ステップ
1. 影響範囲を最終確定する。
2. `MySQLClient` を `SQLiteClient` に置換し、SQL 方言を SQLite 用に変更する。
3. `JDBCClientFactory` を sqlite 固定ルーティングへ変更する。
4. 認証設定を sqlite 前提へ変更し、未使用項目の説明を明記する。
5. Maven 依存を MySQL ドライバから SQLite ドライバへ置換する。
6. テストを SQLite 前提へ更新し、主要処理の回帰を防ぐ。
7. README とテンプレート記述を SQLite 専用に更新する。

## 4. 主要な変更内容
### 4.1 クライアント実装
- 接続 URI を `jdbc:sqlite:{database}` 形式に変更する。
- テーブル定義取得を `DESCRIBE` から `PRAGMA table_info` ベースへ変更する。
- 主キー判定を MySQL の `PRI` 判定から SQLite の `pk` 判定へ変更する。
- ページングを `LIMIT offset, count` から `LIMIT count OFFSET offset` へ変更する。
- UPSERT を `REPLACE INTO` から SQLite 互換構文（`INSERT OR REPLACE INTO` など）へ変更する。
- 識別子クォートを SQLite で安全な形式（ダブルクォート）へ統一する。

### 4.2 ファクトリ・設定
- `JDBCClientFactory` は `driver=sqlite` のみ受理し、他値はサポート外エラーにする。
- `JDBCAuthConfig` のドライバ候補を sqlite のみに変更する。
- `database` 説明を「SQLite DB ファイルのローカルパス」に更新する。
- 互換残し項目（`hostname` / `port` / `username` / `password`）に「SQLite では未使用」を明記する。

### 4.3 依存関係
- `pom.xml` から MySQL JDBC 依存を削除する。
- SQLite JDBC 依存（`org.xerial:sqlite-jdbc`）を追加する。

### 4.4 テスト
- 既存テストを SQLite 前提に更新する。
- 最低限、以下の観点を検証する。
  - 認証検証（接続可否）
  - テーブル一覧取得
  - エンティティ定義取得（主キー判定含む）
  - データ取得（ページング）
  - データ書き込み（INSERT / UPDATE / UPSERT）
  - `driver=mysql` 指定時のサポート外エラー

### 4.5 ドキュメント
- README の MySQL 前提記述を SQLite 専用へ更新する。
- シークレット例を `driver=sqlite` + `database=/tmp/example.db` に統一する。
- Lambda 実行環境での DB ファイル配置制約（例: `/tmp`）を明記する。

## 5. 対象ファイル
- `src/main/java/org/custom/connector/jdbc/client/MySQLClient.java`
- `src/main/java/org/custom/connector/jdbc/client/JDBCClientFactory.java`
- `src/main/java/org/custom/connector/jdbc/config/JDBCAuthConfig.java`
- `src/main/java/org/custom/connector/jdbc/config/JDBCConnectorConfiguration.java`
- `pom.xml`
- `README.md`
- `template.yml`
- `src/test/java/org/custom/connector/jdbc/*.java`

## 6. 検証項目
1. `mvn test` が成功すること。
2. `driver=sqlite`, `database=/tmp/test.db` で認証検証が成功すること。
3. ListEntities / DescribeEntity / QueryData / WriteData が SQLite で期待どおり動作すること。
4. `driver=mysql` を与えた際に明示的なサポート外エラーになること。
5. README 手順で再現できること。

## 7. スコープ
### 対象
- SQLite 専用化に必要な実装、依存、テスト、ドキュメント更新。

### 対象外
- 複数 DB 同時サポート。
- `:memory:` サポート。
- S3/VFS ベースの SQLite 運用。
- 追加の性能最適化施策。