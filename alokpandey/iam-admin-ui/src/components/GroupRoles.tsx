import React, { useState, useEffect } from 'react';
import iamService, { AuthConfig, GroupRole, Role } from '../services/iamService';

interface GroupRolesProps {
  config: AuthConfig;
}

const GroupRoles: React.FC<GroupRolesProps> = ({ config }) => {
  const [groupId, setGroupId] = useState(iamService.EXEC_GROUP_ID);
  const [roleId, setRoleId] = useState(iamService.EXEC_ROLE_ID);
  const [resourceId, setResourceId] = useState(iamService.PRIME_ORG_ID);
  const [groupRoles, setGroupRoles] = useState<GroupRole[]>([]);
  const [availableRoles, setAvailableRoles] = useState<Role[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    loadAvailableRoles();
  }, []);

  const loadAvailableRoles = async () => {
    try {
      const roles = await iamService.getRoles();
      setAvailableRoles(roles);
    } catch (err: any) {
      setError(`Failed to load roles: ${err.message}`);
    }
  };

  const loadGroupRoles = async () => {
    if (!groupId.trim()) {
      setError('Group ID is required');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await iamService.getGroupRoles(config, groupId);
      setGroupRoles(data);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleAssignRole = async () => {
    if (!groupId.trim() || !roleId.trim() || !resourceId.trim()) {
      setError('Group ID, Role ID, and Resource ID are required');
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.assignRoleToGroup(config, groupId, roleId, resourceId);
      setSuccess('Role assigned successfully');
      setRoleId('');
      setResourceId('');
      await loadGroupRoles();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleUnassignRole = async (roleIdToRemove: string, resourceIdToRemove: string) => {
    if (!window.confirm('Are you sure you want to unassign this role?')) {
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.unassignRoleFromGroup(config, groupId, roleIdToRemove, resourceIdToRemove);
      setSuccess('Role unassigned successfully');
      await loadGroupRoles();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>Group Role Assignments</h2>

      <div className="form-section">
        <div className="form-group">
          <label>Group ID:</label>
          <input
            type="text"
            value={groupId}
            onChange={(e) => setGroupId(e.target.value)}
            placeholder="Executives Group ID"
            className="input"
          />
        </div>
        <button onClick={loadGroupRoles} disabled={loading} className="button-secondary">
          Load Group Roles
        </button>
      </div>

      <div className="form-section">
        <h3>Assign Role to Group</h3>
        <div className="form-group">
          <label>Role:</label>
          <select
            value={roleId}
            onChange={(e) => setRoleId(e.target.value)}
            className="input"
          >
            <option value="">Select a role...</option>
            {availableRoles.map(role => (
              <option key={role.roleId} value={role.roleId}>
                {role.roleName} - {role.description}
              </option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <label>Resource ID:</label>
          <input
            type="text"
            value={resourceId}
            onChange={(e) => setResourceId(e.target.value)}
            placeholder="PRIME-GROUP Org ID"
            className="input"
          />
        </div>
        <button onClick={handleAssignRole} disabled={loading} className="button">
          Assign Role
        </button>
      </div>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="table-section">
        <h3>Current Role Assignments</h3>
        
        {loading && <div>Loading...</div>}
        
        {!loading && groupRoles.length === 0 && groupId && <div>No role assignments found</div>}
        
        {!loading && groupRoles.length > 0 && (
          <table className="table">
            <thead>
              <tr>
                <th>Role Name</th>
                <th>Resource ID</th>
                <th>Assigned At</th>
                <th>Assigned By</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {groupRoles.map(gr => (
                <tr key={gr.groupRoleId}>
                  <td>{gr.roleName}</td>
                  <td className="mono">{gr.resourceId}</td>
                  <td>{new Date(gr.assignedAtUTC).toLocaleString()}</td>
                  <td>{gr.assignedBy}</td>
                  <td>
                    <button onClick={() => handleUnassignRole(gr.roleId, gr.resourceId)} className="button-danger">
                      Unassign
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default GroupRoles;

