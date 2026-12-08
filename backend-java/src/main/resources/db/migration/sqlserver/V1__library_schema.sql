CREATE TABLE Authors (
    Id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    FirstName NVARCHAR(MAX) NOT NULL,
    LastName NVARCHAR(MAX) NOT NULL,
    Biography NVARCHAR(MAX) NULL,
    PhotoPath NVARCHAR(MAX) NULL,
    CreateDate DATETIME2 NOT NULL,
    Active BIT NOT NULL,
    Deleted BIT NOT NULL
);

CREATE TABLE Categories (
    Id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    Name NVARCHAR(MAX) NOT NULL,
    CreateDate DATETIME2 NOT NULL,
    Active BIT NOT NULL,
    Deleted BIT NOT NULL
);

CREATE TABLE Books (
    Id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    Title NVARCHAR(MAX) NOT NULL,
    PublishYear INT NOT NULL,
    Description NVARCHAR(MAX) NULL,
    CoverImagePath NVARCHAR(MAX) NULL,
    CategoryId INT NOT NULL,
    AuthorId INT NOT NULL,
    CreateDate DATETIME2 NOT NULL,
    Active BIT NOT NULL,
    Deleted BIT NOT NULL,
    CONSTRAINT FK_Books_Categories FOREIGN KEY (CategoryId) REFERENCES Categories(Id) ON DELETE CASCADE,
    CONSTRAINT FK_Books_Authors FOREIGN KEY (AuthorId) REFERENCES Authors(Id) ON DELETE CASCADE
);

CREATE INDEX IX_Books_CategoryId ON Books(CategoryId);
CREATE INDEX IX_Books_AuthorId ON Books(AuthorId);
