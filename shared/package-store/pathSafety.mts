import path from "node:path";

export function resolvePackageStoreChildPath(
    rootDirectory: string,
    childPath: string,
): string {
    const resolvedRoot = path.resolve(rootDirectory);
    const resolvedChild = path.resolve(resolvedRoot, childPath);
    const relativePath = path.relative(resolvedRoot, resolvedChild);

    if (
        relativePath == "" ||
        relativePath.startsWith("..") ||
        path.isAbsolute(relativePath)
    ) {
        throw new Error("Package-store path escaped its root directory.");
    }

    return resolvedChild;
}
