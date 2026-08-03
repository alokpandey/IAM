import React, { useState, useEffect } from 'react';
import iamService, { AuthConfig, Group } from '../services/iamService';

interface GroupManagementProps {
  config: AuthConfig;
}

const GroupManagement: React.FC<GroupManagementProps> = ({ config }) => {
  const [groups, setGroups] = useState<Group[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  
  const [groupName, setGroupName] = useState('');
  const [description, setDescription] = useState('');

  const loadGroups = async () => {
    if (!config.token) {
      setError('Please configure access token first');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await iamService.getGroups(config);
      setGroups(data);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (config.token) {
      loadGroups();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [config.token, config.tenantId]);

  const handleCreate = async () => {
    if (!groupName.trim()) {
      setError('Group name is required');
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.createGroup(config, groupName, description);
      setSuccess('Group created successfully');
      setGroupName('');
      setDescription('');
      await loadGroups();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (groupId: string) => {
    if (!window.confirm('Are you sure you want to delete this group?')) {
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.deleteGroup(config, groupId);
      setSuccess('Group deleted successfully');
      await loadGroups();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>Group Management</h2>

      <div className="form-section">
        <h3>Create New Group</h3>
        <div className="form-group">
          <label>Group Name:</label>
          <input
            type="text"
            value={groupName}
            onChange={(e) => setGroupName(e.target.value)}
            className="input"
          />
        </div>
        <div className="form-group">
          <label>Description:</label>
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="input"
          />
        </div>
        <button onClick={handleCreate} disabled={loading} className="button">
          Create Group
        </button>
      </div>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="table-section">
        <h3>Existing Groups</h3>
        <button onClick={loadGroups} disabled={loading} className="button-secondary">
          Refresh
        </button>
        
        {loading && <div>Loading...</div>}
        
        {!loading && groups.length === 0 && <div>No groups found</div>}
        
        {!loading && groups.length > 0 && (
          <table className="table">
            <thead>
              <tr>
                <th>Group Name</th>
                <th>Description</th>
                <th>Group ID</th>
                <th>Created At</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {groups.map(group => (
                <tr key={group.userGroupId}>
                  <td>{group.groupName}</td>
                  <td>{group.description}</td>
                  <td className="mono">{group.userGroupId}</td>
                  <td>{new Date(group.createdAtUTC).toLocaleString()}</td>
                  <td>
                    <button onClick={() => handleDelete(group.userGroupId)} className="button-danger">
                      Delete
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

export default GroupManagement;

