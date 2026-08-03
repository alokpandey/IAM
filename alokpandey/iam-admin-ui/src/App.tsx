import React, { useState } from 'react';
import './App.css';
import GroupManagement from './components/GroupManagement';
import GroupMembers from './components/GroupMembers';
import GroupRoles from './components/GroupRoles';
import UserRoles from './components/UserRoles';
import AccessCheck from './components/AccessCheck';
import Configuration from './components/Configuration';
import iamService from './services/iamService';

function App() {
  const [activeTab, setActiveTab] = useState('config');
  const [tenantId, setTenantId] = useState(iamService.PRIME_TENANT_ID);
  const [token, setToken] = useState('');

  const tabs = [
    { id: 'config', label: 'Configuration' },
    { id: 'groups', label: 'Groups' },
    { id: 'members', label: 'Group Members' },
    { id: 'groupRoles', label: 'Group Roles' },
    { id: 'userRoles', label: 'User Roles' },
    { id: 'access', label: 'Check Access' },
  ];

  const renderContent = () => {
    const config = { tenantId, token };
    
    switch (activeTab) {
      case 'config':
        return <Configuration onConfigUpdate={(newTenantId, newToken) => {
          setTenantId(newTenantId);
          setToken(newToken);
        }} />;
      case 'groups':
        return <GroupManagement config={config} />;
      case 'members':
        return <GroupMembers config={config} />;
      case 'groupRoles':
        return <GroupRoles config={config} />;
      case 'userRoles':
        return <UserRoles config={config} />;
      case 'access':
        return <AccessCheck config={config} />;
      default:
        return null;
    }
  };

  return (
    <div className="app">
      <header className="app-header">
        <h1>IAM Admin Console</h1>
      </header>
      
      <nav className="app-nav">
        {tabs.map(tab => (
          <button
            key={tab.id}
            className={activeTab === tab.id ? 'tab-active' : 'tab'}
            onClick={() => setActiveTab(tab.id)}
          >
            {tab.label}
          </button>
        ))}
      </nav>

      <main className="app-content">
        {renderContent()}
      </main>
    </div>
  );
}

export default App;

