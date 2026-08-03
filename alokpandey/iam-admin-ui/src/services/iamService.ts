const BASE_URL = 'http://localhost:8080/api';

// Hardcoded PRIME-GROUP configuration
const SP_CLIENT_ID = 'bca3e3f4-473a-49da-9631-6e7b3aba7b4a';
const SP_CLIENT_SECRET = '${SECRET_REDACTED}';
const AZURE_TENANT_ID = 'f31dc09f-b3a3-4fe5-92bd-f91499994fc4';
const PRIME_TENANT_ID = 'c50e00b9-41aa-4c56-8f61-9b0061617fe3';
const PRIME_ORG_ID = '4c93629b-2323-46c2-abd1-53942129ed10';
const ALOK_USER_ID = 'a49d6f2d-a461-4ab6-b55c-e5ce703e165a';
const EXEC_GROUP_ID = 'aae3711c-d83e-4422-a62d-a3d430d379a9';
const EXEC_ROLE_ID = 'f7c59f99-37e6-42f3-8a3d-b2c5e4d87bda';

export interface AuthConfig {
  tenantId: string;
  token: string;
}

export interface Group {
  groupId: string;
  groupName: string;
  description: string;
  tenantId: string;
  createdAtUTC: string;
  createdBy: string;
}

export interface GroupMember {
  userId: string;
  groupId: string;
  userEmail?: string;
  createdAtUTC: string;
  createdBy: string;
}

export interface GroupRole {
  groupRoleId: string;
  groupId: string;
  roleId: string;
  roleName: string;
  resourceId: string;
  assignedAtUTC: string;
  assignedBy: string;
}

export interface RoleAssignment {
  scopeAssignmentId: string;
  userId: string;
  roleId: string;
  roleName: string;
  resourceId: string;
  assignedAtUTC: string;
  assignedBy: string;
}

export interface Role {
  roleId: string;
  roleName: string;
  description: string;
}

export interface User {
  userId: string;
  email: string;
  firstName: string;
  lastName: string;
}

export interface AuthorizationRequest {
  userId: string;
  resourceId: string;
  action: string;
}

export interface AuthorizationResponse {
  allowed: boolean;
  reason: string;
  userId: string;
  resourceId: string;
  action: string;
}

export class IAMService {
  // Export constants for UI use
  public readonly PRIME_TENANT_ID = PRIME_TENANT_ID;
  public readonly PRIME_ORG_ID = PRIME_ORG_ID;
  public readonly ALOK_USER_ID = ALOK_USER_ID;
  public readonly EXEC_GROUP_ID = EXEC_GROUP_ID;
  public readonly EXEC_ROLE_ID = EXEC_ROLE_ID;

  private getHeaders(token: string): HeadersInit {
    return {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
    };
  }

  async getGroups(config: AuthConfig): Promise<Group[]> {
    const response = await fetch(`${BASE_URL}/groups?tenantId=${config.tenantId}`, {
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to fetch groups: ${response.statusText}`);
    return response.json();
  }

  async createGroup(config: AuthConfig, groupName: string, description: string): Promise<Group> {
    const response = await fetch(`${BASE_URL}/groups?tenantId=${config.tenantId}`, {
      method: 'POST',
      headers: this.getHeaders(config.token),
      body: JSON.stringify({ groupName, description }),
    });
    if (!response.ok) throw new Error(`Failed to create group: ${response.statusText}`);
    return response.json();
  }

  async deleteGroup(config: AuthConfig, groupId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}?tenantId=${config.tenantId}`, {
      method: 'DELETE',
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to delete group: ${response.statusText}`);
  }

  async getGroupMembers(config: AuthConfig, groupId: string): Promise<GroupMember[]> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/members?tenantId=${config.tenantId}`, {
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to fetch members: ${response.statusText}`);
    return response.json();
  }

  async addGroupMember(config: AuthConfig, groupId: string, userId: string): Promise<GroupMember> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/members?tenantId=${config.tenantId}`, {
      method: 'POST',
      headers: this.getHeaders(config.token),
      body: JSON.stringify({ userId }),
    });
    if (!response.ok) throw new Error(`Failed to add member: ${response.statusText}`);
    return response.json();
  }

  async removeGroupMember(config: AuthConfig, groupId: string, userId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/members/${userId}?tenantId=${config.tenantId}`, {
      method: 'DELETE',
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to remove member: ${response.statusText}`);
  }

  async getGroupRoles(config: AuthConfig, groupId: string): Promise<GroupRole[]> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/roles?tenantId=${config.tenantId}`, {
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to fetch group roles: ${response.statusText}`);
    return response.json();
  }

  async assignRoleToGroup(config: AuthConfig, groupId: string, roleId: string, resourceId: string): Promise<GroupRole> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/roles?tenantId=${config.tenantId}`, {
      method: 'POST',
      headers: this.getHeaders(config.token),
      body: JSON.stringify({ roleId, resourceId }),
    });
    if (!response.ok) throw new Error(`Failed to assign role: ${response.statusText}`);
    return response.json();
  }

  async unassignRoleFromGroup(config: AuthConfig, groupId: string, roleId: string, resourceId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/groups/${groupId}/roles/${roleId}/resources/${resourceId}?tenantId=${config.tenantId}`, {
      method: 'DELETE',
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to unassign role: ${response.statusText}`);
  }

  async getRoles(): Promise<Role[]> {
    const response = await fetch(`${BASE_URL}/roles`);
    if (!response.ok) throw new Error(`Failed to fetch roles: ${response.statusText}`);
    return response.json();
  }

  async getUserRoleAssignments(config: AuthConfig, userId: string): Promise<RoleAssignment[]> {
    const response = await fetch(`${BASE_URL}/role-assignments/user/${userId}?tenantId=${config.tenantId}`, {
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to fetch user role assignments: ${response.statusText}`);
    return response.json();
  }

  async assignRoleToUser(config: AuthConfig, userId: string, roleId: string, resourceId: string): Promise<RoleAssignment> {
    const response = await fetch(`${BASE_URL}/role-assignments?tenantId=${config.tenantId}`, {
      method: 'POST',
      headers: this.getHeaders(config.token),
      body: JSON.stringify({ userId, roleId, resourceId }),
    });
    if (!response.ok) throw new Error(`Failed to assign role to user: ${response.statusText}`);
    return response.json();
  }

  async revokeRoleAssignment(config: AuthConfig, assignmentId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/role-assignments/${assignmentId}?tenantId=${config.tenantId}`, {
      method: 'DELETE',
      headers: this.getHeaders(config.token),
    });
    if (!response.ok) throw new Error(`Failed to revoke role assignment: ${response.statusText}`);
  }

  async checkAccess(config: AuthConfig, request: AuthorizationRequest): Promise<AuthorizationResponse> {
    const response = await fetch(`${BASE_URL}/authorize/check?tenantId=${config.tenantId}`, {
      method: 'POST',
      headers: this.getHeaders(config.token),
      body: JSON.stringify(request),
    });
    if (!response.ok) throw new Error(`Failed to check access: ${response.statusText}`);
    return response.json();
  }

  async getToken(): Promise<string> {
    // Use backend proxy to avoid CORS issues
    const response = await fetch(`${BASE_URL}/auth/token`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        tenantId: AZURE_TENANT_ID,
        clientId: SP_CLIENT_ID,
        clientSecret: SP_CLIENT_SECRET,
        scope: `api://${SP_CLIENT_ID}/.default`,
      }),
    });
    if (!response.ok) {
      const error = await response.text();
      throw new Error(`Failed to get token: ${error}`);
    }
    const data = await response.json();
    return data.access_token;
  }
}

const iamService = new IAMService();
export default iamService;

