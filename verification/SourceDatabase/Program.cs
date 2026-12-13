using System.Text.Json;
using Data.Contexts;
using Microsoft.Data.SqlClient;
using Microsoft.EntityFrameworkCore;

// Test helper only: original C# application, services and migrations remain unchanged.
var connection = Environment.GetEnvironmentVariable("ConnectionStrings__default")
    ?? throw new InvalidOperationException("Test SQL Server connection is required.");
var settings = new SqlConnectionStringBuilder(connection);
if (settings.InitialCatalog != "library_comparison_source" || settings.DataSource != "127.0.0.1,1433")
    throw new InvalidOperationException("Only the disposable local comparison database is allowed.");
var options = new DbContextOptionsBuilder<LibraryDbContext>().UseSqlServer(connection).Options;
await using var db = new LibraryDbContext(options);
if (args.Length == 1 && args[0] == "migrate")
{
    await db.Database.MigrateAsync();
    Console.WriteLine("Original EF Core migrations applied.");
    return;
}
if (args.Length != 1 || args[0] != "snapshot")
    throw new ArgumentException("Expected migrate or snapshot.");
var snapshot = new {
    books = await db.Books.AsNoTracking().OrderBy(b => b.Id).Select(b => new {
        id = b.Id, title = b.Title, publishYear = b.PublishYear, description = b.Description,
        authorId = b.AuthorId, categoryId = b.CategoryId, active = b.Active, deleted = b.Deleted,
        author = b.Author.FirstName + " " + b.Author.LastName, category = b.Category.Name,
        cover = b.CoverImagePath
    }).ToListAsync(),
    authors = await db.Authors.AsNoTracking().OrderBy(a => a.Id).Select(a => new {
        id = a.Id, firstName = a.FirstName, lastName = a.LastName,
        biography = a.Biography, active = a.Active, deleted = a.Deleted
    }).ToListAsync(),
    categories = await db.Categories.AsNoTracking().OrderBy(c => c.Id).Select(c => new {
        id = c.Id, name = c.Name, active = c.Active, deleted = c.Deleted
    }).ToListAsync()
};
Console.WriteLine(JsonSerializer.Serialize(snapshot));
