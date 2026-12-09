using Microsoft.EntityFrameworkCore.Migrations;
using Npgsql.EntityFrameworkCore.PostgreSQL.Metadata;

#nullable disable

#pragma warning disable CA1814 // Prefer jagged arrays over multidimensional

namespace ParcelDeliveryTracking.DataServer.Migrations
{
    /// <inheritdoc />
    public partial class AddShipmentMovements : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.AddColumn<int>(
                name: "CenterId",
                table: "StatusHistories",
                type: "integer",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "EventType",
                table: "StatusHistories",
                type: "text",
                nullable: false,
                defaultValue: "Status Update");

            migrationBuilder.AddColumn<int>(
                name: "CurrentCenterId",
                table: "Shipments",
                type: "integer",
                nullable: true);

            migrationBuilder.CreateTable(
                name: "DistributionCenters",
                columns: table => new
                {
                    Id = table.Column<int>(type: "integer", nullable: false)
                        .Annotation("Npgsql:IdentitySequenceOptions", "'5', '1', '', '', 'False', '1'")
                        .Annotation("Npgsql:ValueGenerationStrategy", NpgsqlValueGenerationStrategy.IdentityByDefaultColumn),
                    Name = table.Column<string>(type: "text", nullable: false),
                    IsActive = table.Column<bool>(type: "boolean", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DistributionCenters", x => x.Id);
                });

            migrationBuilder.InsertData(
                table: "DistributionCenters",
                columns: new[] { "Id", "IsActive", "Name" },
                values: new object[,]
                {
                    { 1, true, "Horsens Hub" },
                    { 2, true, "Aarhus" },
                    { 3, true, "Copenhagen" },
                    { 4, true, "Odense" }
                });

            migrationBuilder.CreateIndex(
                name: "IX_StatusHistories_CenterId",
                table: "StatusHistories",
                column: "CenterId");

            migrationBuilder.CreateIndex(
                name: "IX_Shipments_CurrentCenterId",
                table: "Shipments",
                column: "CurrentCenterId");

            migrationBuilder.CreateIndex(
                name: "IX_DistributionCenters_Name",
                table: "DistributionCenters",
                column: "Name",
                unique: true);

            migrationBuilder.AddForeignKey(
                name: "FK_Shipments_DistributionCenters_CurrentCenterId",
                table: "Shipments",
                column: "CurrentCenterId",
                principalTable: "DistributionCenters",
                principalColumn: "Id",
                onDelete: ReferentialAction.Restrict);

            migrationBuilder.AddForeignKey(
                name: "FK_StatusHistories_DistributionCenters_CenterId",
                table: "StatusHistories",
                column: "CenterId",
                principalTable: "DistributionCenters",
                principalColumn: "Id",
                onDelete: ReferentialAction.Restrict);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropForeignKey(
                name: "FK_Shipments_DistributionCenters_CurrentCenterId",
                table: "Shipments");

            migrationBuilder.DropForeignKey(
                name: "FK_StatusHistories_DistributionCenters_CenterId",
                table: "StatusHistories");

            migrationBuilder.DropTable(
                name: "DistributionCenters");

            migrationBuilder.DropIndex(
                name: "IX_StatusHistories_CenterId",
                table: "StatusHistories");

            migrationBuilder.DropIndex(
                name: "IX_Shipments_CurrentCenterId",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "CenterId",
                table: "StatusHistories");

            migrationBuilder.DropColumn(
                name: "EventType",
                table: "StatusHistories");

            migrationBuilder.DropColumn(
                name: "CurrentCenterId",
                table: "Shipments");
        }
    }
}
