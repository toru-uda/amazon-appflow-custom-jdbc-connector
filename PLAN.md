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

## 8. 今後の TODO: Java バージョンアップ
### 8.1 目的
- AWS Lambda にデプロイする Java ランタイムを現行の Java 11 から、将来的に Java 17 または Java 21 へ更新する。
- AL2 ベースのランタイム依存を減らし、長期的な保守性とサポート期間を改善する。

### 8.2 候補
- 第一候補: Java 21
  - AWS Lambda の managed runtime として利用可能。
  - Amazon Linux 2023 ベースのため、将来性が高い。
- 第二候補: Java 17
  - Java 11 からの移行差分が比較的小さい。
  - ただし Amazon Linux 2 ベースであり、長期的には再度見直しが必要になる可能性がある。

### 8.3 変更対象
- `template.yml`
  - Lambda Runtime を `java11` から `java17` または `java21` に変更する。
- `pom.xml`
  - `maven.compiler.source` / `maven.compiler.target` を更新する。
  - 必要に応じて `maven.compiler.release` の利用も検討する。
- `Dockerfile`
  - ベースイメージを Java 11 から対象バージョンへ更新する。
- `README.md`
  - 必要 Java バージョン、ビルド手順、運用前提を更新する。

### 8.4 関連作業
1. Java 17 / 21 のどちらを採用するか決定する。
2. ローカル開発環境と CI で対象 JDK を利用できるようにする。
3. `template.yml` の Lambda Runtime を更新する。
4. `pom.xml` のコンパイルターゲットを更新する。
5. `Dockerfile` のベースイメージを更新する。
6. `mvn test` と `mvn package` を再実行し、ビルドとテストが成功することを確認する。
7. AWS 上の Lambda でデプロイ後に接続確認を行う。
8. README の前提条件とデプロイ手順を更新する。

### 8.5 想定される問題点
- AWS Lambda のランタイム変更により、Amazon Linux 2 から Amazon Linux 2023 へ実行環境が変わる可能性がある。
- `sqlite-jdbc` はネイティブライブラリを含むため、新しい Lambda 実行環境で実際に接続できるか確認が必要。
- 依存ライブラリや AppFlow Custom Connector SDK が新しい Java ランタイムで問題なく動作するか事前確認が必要。
- Java バージョン更新後、ローカルの JDK と Lambda 実行環境の差分で想定外の挙動が出る可能性がある。
- Java 21 を選ぶ場合、言語機能よりもランタイム差分の影響確認を優先する必要がある。

### 8.6 検証項目
- `mvn test` が成功すること。
- `mvn package` が成功し、Lambda 配布物を作成できること。
- Lambda にデプロイ後、ValidateCredentials が成功すること。
- SQLite DB ファイルに対する ListEntities / DescribeEntity / QueryData / WriteData が Lambda 上で期待どおり動作すること。
- Java ランタイム更新後も Secrets Manager からの資格情報取得が期待どおり動作すること。

### 8.7 判断メモ
- 変更リスクを抑えるなら Java 17。
- 長期運用とサポート期間を優先するなら Java 21。
- 実施時は、まず Java 17/21 のどちらかへ上げるためのブランチを切り、Lambda 上の実機確認まで含めて判断する。