import React, { useState } from 'react';
import iamService, { AuthConfig, GroupMember } from '../services/iamService';

interface GroupMembersProps {
  config: AuthConfig;
}

const GroupMembers: React.FC<GroupMembersProps> = ({ config }) => {
  const [groupId, setGroupId] = useState(iamService.EXEC_GROUP_ID);
  const [userId, setUserId] = useState(iamService.ALOK_USER_ID);
  const [members, setMembers] = useState<GroupMember[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadMembers = async () => {
    if (!groupId.trim()) {
      setError('Group ID is required');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await iamService.getGroupMembers(config, groupId);
      setMembers(data);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleAddMember = async () => {
    if (!groupId.trim() || !userId.trim()) {
      setError('Group ID and User ID are required');
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.addGroupMember(config, groupId, userId);
      setSuccess('Member added successfully');
      setUserId('');
      await loadMembers();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleRemoveMember = async (memberUserId: string) => {
    if (!window.confirm('Are you sure you want to remove this member?')) {
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.removeGroupMember(config, groupId, memberUserId);
      setSuccess('Member removed successfully');
      await loadMembers();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>Group Members</h2>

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
        <button onClick={loadMembers} disabled={loading} className="button-secondary">
          Load Members
        </button>
      </div>

      <div className="form-section">
        <h3>Add Member</h3>
        <div className="form-group">
          <label>User ID:</label>
          <input
            type="text"
            value={userId}
            onChange={(e) => setUserId(e.target.value)}
            placeholder="Alok User ID"
            className="input"
          />
        </div>
        <button onClick={handleAddMember} disabled={loading} className="button">
          Add Member
        </button>
      </div>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="table-section">
        <h3>Current Members</h3>
        
        {loading && <div>Loading...</div>}
        
        {!loading && members.length === 0 && groupId && <div>No members found in this group</div>}
        
        {!loading && members.length > 0 && (
          <table className="table">
            <thead>
              <tr>
                <th>User ID</th>
                <th>User Email</th>
                <th>Added At</th>
                <th>Added By</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {members.map(member => (
                <tr key={member.userId}>
                  <td className="mono">{member.userId}</td>
                  <td>{member.userEmail || 'N/A'}</td>
                  <td>{new Date(member.createdAtUTC).toLocaleString()}</td>
                  <td>{member.createdBy}</td>
                  <td>
                    <button onClick={() => handleRemoveMember(member.userId)} className="button-danger">
                      Remove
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

export default GroupMembers;

